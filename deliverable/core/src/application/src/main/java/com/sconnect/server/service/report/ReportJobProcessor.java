// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.report;

import com.google.protobuf.InvalidProtocolBufferException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.sconnect.rule.engine.api.NotificationCenter;
import com.sconnect.rule.engine.mail.ScMsgToEmailNode;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.ApiUsageRecordKey;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.ApiUsageLimitsExceededException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.data.job.JobStatus;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.common.data.job.ReportJobConfiguration;
import com.sconnect.server.common.data.job.ReportJobResult;
import com.sconnect.server.common.data.job.task.ReportTask;
import com.sconnect.server.common.data.job.task.Task;
import com.sconnect.server.common.data.job.task.TaskResult;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.notification.NotificationRequest;
import com.sconnect.server.common.data.notification.NotificationRequestConfig;
import com.sconnect.server.common.data.notification.NotificationRequestStats;
import com.sconnect.server.common.data.notification.NotificationRequestStatus;
import com.sconnect.server.common.data.notification.info.ReportGeneratedNotificationInfo;
import com.sconnect.server.common.data.report.Report;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.gen.MsgProtos;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.dao.notification.NotificationRequestService;
import com.sconnect.server.dao.report.ReportTemplateService;
import com.sconnect.server.dao.user.UserService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.common.SimpleScQueueCallback;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.service.apiusage.ScApiUsageStateService;
import com.sconnect.server.service.executors.NotificationExecutorService;
import com.sconnect.server.service.job.JobProcessor;
import com.sconnect.server.service.security.model.token.AccessJwtToken;
import com.sconnect.server.service.security.permission.OwnersCacheService;
import com.sconnect.server.service.security.system.SystemSecurityService;

import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;


@Slf4j
@Component
@RequiredArgsConstructor
public class ReportJobProcessor implements JobProcessor {

    public static final String REPORT_CREATION_DISABLED = "Report creation is disabled";

    private final ReportTemplateService reportTemplateService;
    private final SystemSecurityService systemSecurityService;
    @Lazy
    private final NotificationCenter notificationCenter;
    private final NotificationRequestService notificationRequestService;
    private final NotificationExecutorService notificationExecutor;
    private final ScClusterService clusterService;
    private final PartitionService partitionService;
    private final OwnersCacheService ownersCacheService;
    @Lazy
    private final ActorSystemContext actorSystemContext;
    private final ScApiUsageStateService apiUsageStateService;
    private final ScApiUsageReportClient apiUsageClient;
    private final UserService userService;

    @Override
    public int process(Job job, Consumer<Task<?>> taskConsumer) throws Exception {
        ReportJobConfiguration configuration = job.getConfiguration();
        if (configuration.getReportTemplateId() == null) {
            throw new IllegalArgumentException("Report template must be specified");
        }
        if (job.getCustomerId() != null) {
            if (CollectionsUtil.isNotEmpty(configuration.getTargets())) {
                throw new IllegalArgumentException("Notification targets are not supported for customer report jobs");
            }
            if (configuration.getNotificationTemplateId() != null) {
                throw new IllegalArgumentException("Notification template is not supported for customer report jobs");
            }
        }
        boolean creationEnabled = apiUsageStateService.getApiUsageState(job.getTenantId()).isReportCreationEnabled();
        if (!creationEnabled) {
            throw new ApiUsageLimitsExceededException(REPORT_CREATION_DISABLED);
        }
        ReportTemplate reportTemplate = reportTemplateService.findReportTemplateById(job.getTenantId(), configuration.getReportTemplateId());
        User user = userService.findUserById(job.getTenantId(), configuration.getUserId());
        AccessJwtToken accessToken = systemSecurityService.createUserAccessToken(job.getTenantId(), configuration.getUserId());
        EntityId userOwnerId = ownersCacheService.getOwner(job.getTenantId(), configuration.getUserId());

        ReportTask task = ReportTask.builder()
                .tenantId(job.getTenantId())
                .customerId(user.getCustomerId())
                .jobId(job.getId())
                .key(configuration.getTasksKey())
                .reportTemplateId(reportTemplate.getId())
                .reportTemplateConfig(reportTemplate.getConfiguration())
                .timezone(configuration.getTimezone())
                .makePublic(configuration.isMakePublic())
                .userId(configuration.getUserId())
                .userOwnerId(userOwnerId)
                .originator(configuration.getOriginator())
                .accessToken(accessToken.getToken())
                .accessTokenExpirationTs(accessToken.getClaims().getExpiration().getTime())
                .nonProduction(false)
                .build();
        taskConsumer.accept(task);
        return 1;
    }

    @Override
    public void reprocess(Job job, List<TaskResult> failures, Consumer<Task<?>> taskConsumer) throws Exception {
        process(job, taskConsumer);
    }

    @Override
    public void onJobFinished(Job job) {
        ReportJobResult result = (ReportJobResult) job.getResult();
        ReportJobConfiguration configuration = job.getConfiguration();
        TenantId tenantId = job.getTenantId();

        if (configuration.getOutputScMsgProto() != null) {
            try {
                produceOutputMsg(job, configuration, result);
            } catch (Exception e) {
                log.error("[{}] Failed to produce rule engine output msg for job {}", tenantId, job.getId(), e);
            }
        }
        if (job.getStatus() == JobStatus.COMPLETED) {
            apiUsageClient.report(job.getTenantId(), null, ApiUsageRecordKey.GENERATED_REPORTS_COUNT);

            Report report = result.getReport();
            if (CollectionsUtil.isNotEmpty(configuration.getTargets()) && configuration.getNotificationTemplateId() != null) {
                String reportPublicUrl = buildPublicReportUrl(tenantId, job, report);
                NotificationRequest notificationRequest = NotificationRequest.builder()
                        .tenantId(tenantId)
                        .targets(configuration.getTargets())
                        .templateId(configuration.getNotificationTemplateId())
                        .originatorEntityId(report.getUserId())
                        .info(ReportGeneratedNotificationInfo.builder()
                                .tenantId(tenantId)
                                .customerId(report.getCustomerId())
                                .reportFormat(report.getFormat())
                                .reportName(report.getName())
                                .reportPublicUrl(reportPublicUrl)
                                .userId(report.getUserId())
                                .build())
                        .build();
                processNotification(notificationRequest, report);
            } else if (configuration.getNotificationRequests() != null) {
                configuration.getNotificationRequests().forEach(notificationRequest -> {
                    processNotification(notificationRequest, report);
                });
            }
        } else {
            if (configuration.getNotificationRequests() != null) {
                RuntimeException error = new RuntimeException("Failed to generate report: " + job.getError());
                configuration.getNotificationRequests().forEach(notificationRequest -> {
                    NotificationRequestStats stats = notificationRequest.getStats();
                    if (stats == null) {
                        stats = new NotificationRequestStats();
                    }
                    stats.reportGeneralError(error);
                    notificationRequestService.updateNotificationRequest(tenantId, notificationRequest.getId(), NotificationRequestStatus.SENT, stats);
                });
            }

        }
    }

    private String buildPublicReportUrl(TenantId tenantId, Job job, Report report) {
        if (report.getPublicKey() == null) {
            return "";
        }
        Authority authority = job.getCustomerId() != null ? Authority.CUSTOMER_USER : Authority.TENANT_ADMIN;
        String baseUrl = systemSecurityService.getBaseUrl(authority, tenantId, report.getCustomerId(), null);
        return baseUrl + "/api/v2/report/public/" + report.getPublicKey() + "/download";
    }

    private void processNotification(NotificationRequest notificationRequest, Report report) {
        TenantId tenantId = report.getTenantId();
        NotificationRequestConfig requestConfig;
        if (notificationRequest.getAdditionalConfig() != null) {
            requestConfig = notificationRequest.getAdditionalConfig();
        } else {
            requestConfig = new NotificationRequestConfig();
        }
        requestConfig.setReports(List.of(report.getId()));
        notificationRequest.setAdditionalConfig(requestConfig);

        log.debug("[{}] Submitting notification request with report: {}", tenantId, notificationRequest);
        notificationExecutor.executeAsync(() -> {
            try {
                notificationCenter.processNotificationRequest(tenantId, notificationRequest, null);
            } catch (Exception e) {
                log.error("[{}] Failed to process notification request: {}", tenantId, notificationRequest, e);
            }
        });
    }

    private void produceOutputMsg(Job job, ReportJobConfiguration configuration, ReportJobResult result) {
        TenantId tenantId = job.getTenantId();
        ScMsg outputMsg;
        try {
            outputMsg = ScMsg.fromProto(configuration.getQueueName(), MsgProtos.ScMsgProto.parseFrom(
                    Base64.getDecoder().decode(configuration.getOutputScMsgProto())), null);
        } catch (InvalidProtocolBufferException e) {
            throw new RuntimeException(e);
        }
        String relationType;
        String error = job.getStatus() == JobStatus.COMPLETED ? null : job.getError();
        if (error != null) {
            relationType = ScNodeConnectionType.FAILURE;
        } else {
            relationType = ScNodeConnectionType.SUCCESS;
            outputMsg.getMetaData().putValue(ScMsgToEmailNode.REPORTS, result.getReport().getId().toString());
        }

        TransportProtos.ToRuleEngineMsg.Builder ruleEngineMsg = TransportProtos.ToRuleEngineMsg.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setScMsgProto(ScMsg.toProto(outputMsg))
                .addRelationTypes(relationType);
        if (error != null) {
            ruleEngineMsg.setFailureMessage(error);
        }
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_RULE_ENGINE, outputMsg.getQueueName(), tenantId, outputMsg.getOriginator());
        clusterService.pushMsgToRuleEngine(tpi, outputMsg.getId(), ruleEngineMsg.build(), new SimpleScQueueCallback(scQueueMsgMetadata -> {
            actorSystemContext.persistDebugOutputIfNeeded(tenantId, configuration.getRuleNode(), outputMsg, Set.of(relationType), null, error);
        }, throwable -> {
            log.error("[{}] Failed to send msg {}", tenantId, ruleEngineMsg, throwable);
        }));
    }

    @Override
    public JobType getType() {
        return JobType.REPORT;
    }

}
