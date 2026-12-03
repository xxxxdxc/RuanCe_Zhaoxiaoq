// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.report;

import com.sconnect.common.util.DonAsynchron;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.external.ScAbstractExternalNode;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.data.job.ReportJobConfiguration;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.report.ReportConfig;
import com.sconnect.server.common.msg.ScMsg;

import java.util.Base64;

@RuleNode(
        type = ComponentType.ACTION,
        name = "generate report",
        configClazz = ScGenerateReportV2NodeConfiguration.class,
        nodeDescription = "Generates report",
        nodeDetails = "Generates report, creating a \"Report generation\" task in the task manager. The output metadata of the node contains \"reports\" field with the generated report id.",
        configDirective = "scActionNodeGenerateReportConfig",
        icon = "description",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/generate-report/"
)
public class ScGenerateReportV2Node extends ScAbstractExternalNode {

    private ScGenerateReportV2NodeConfiguration config;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        super.init(ctx);
        this.config = ScNodeUtils.convert(configuration, ScGenerateReportV2NodeConfiguration.class);
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg scMsg) {
        TenantId tenantId = ctx.getTenantId();
        ReportConfig reportConfig;
        if (config.isUseConfigFromMessage()) {
            reportConfig = JacksonUtil.fromString(scMsg.getData(), ReportConfig.class);
        } else {
            reportConfig = config.getConfig();
        }
        if (reportConfig == null) {
            throw new IllegalArgumentException("Report configuration is missing");
        }

        Job job = Job.newReportJob()
                .tenantId(tenantId)
                .reportTemplateId(reportConfig.getReportTemplateId())
                .userId(reportConfig.getUserId())
                .timezone(reportConfig.getTimezone())
                .makePublic(reportConfig.isMakePublic())
                .originator(scMsg.getOriginator())
                .targets(reportConfig.getTargets())
                .notificationTemplateId(reportConfig.getNotificationTemplateId())
                .build();
        ReportJobConfiguration configuration = job.getConfiguration();

        var msg = ackIfNeeded(ctx, scMsg);

        ScMsg outputMsg = ScMsg.newMsg(msg, msg.getQueueName(), ctx.getSelf().getRuleChainId(), ctx.getSelfId());
        configuration.setRuleNode(ctx.getSelf());
        configuration.setOutputScMsgProto(Base64.getEncoder().encodeToString(ScMsg.toProto(outputMsg).toByteArray()));
        configuration.setQueueName(msg.getQueueName());

        DonAsynchron.withCallback(ctx.getJobManager().submitJob(job), result -> {
            //TODO: implement job completion callback
        }, error -> {
            ctx.tellFailure(scMsg, error);
        });
    }

}
