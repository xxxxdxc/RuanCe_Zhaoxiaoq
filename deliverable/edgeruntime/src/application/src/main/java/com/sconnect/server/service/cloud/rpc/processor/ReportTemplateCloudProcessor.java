// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.id.ReportTemplateId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.gen.edge.v1.ReportTemplateUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.report.BaseReportTemplateProcessor;

import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class ReportTemplateCloudProcessor extends BaseReportTemplateProcessor {

    public ListenableFuture<Void> processReportTemplateMsgFromCloud(TenantId tenantId, ReportTemplateUpdateMsg reportTemplateUpdateMsg) {
        ReportTemplateId reportTemplateId = new ReportTemplateId(new UUID(reportTemplateUpdateMsg.getIdMSB(), reportTemplateUpdateMsg.getIdLSB()));
        try {
            cloudSynchronizationManager.getSync().set(true);

            switch (reportTemplateUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE:
                case ENTITY_UPDATED_RPC_MESSAGE:
                    Boolean created = super.saveOrUpdateReportTemplate(tenantId, reportTemplateId, reportTemplateUpdateMsg);
                    if (created) {
                        pushReportTemplateCreatedEventToRuleEngine(tenantId, reportTemplateId);
                        return Futures.immediateFuture(null);
                    }
                    break;
                case ENTITY_DELETED_RPC_MESSAGE:
                    deleteReportTemplate(tenantId, reportTemplateId);
                case UNRECOGNIZED:
                    return handleUnsupportedMsgType(reportTemplateUpdateMsg.getMsgType());
            }
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
        return Futures.immediateFuture(null);
    }

    @Override
    public UplinkMsg convertCloudEventToUplink(CloudEvent cloudEvent) {
        ReportTemplateId reportTemplateId = new ReportTemplateId(cloudEvent.getEntityId());
        switch (cloudEvent.getAction()) {
            case ADDED, UPDATED -> {
                ReportTemplate reportTemplate = edgeCtx.getReportTemplateService().findReportTemplateById(cloudEvent.getTenantId(), reportTemplateId);
                if (reportTemplate != null) {
                    UpdateMsgType msgType = getUpdateMsgType(cloudEvent.getAction());
                    ReportTemplateUpdateMsg reportTemplateUpdateMsg = EdgeMsgConstructorUtils.constructReportTemplateUpdatedMsg(msgType, reportTemplate);
                    return UplinkMsg.newBuilder()
                            .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                            .addReportTemplateUpdateMsg(reportTemplateUpdateMsg).build();
                } else {
                    log.info("Skipping event as report template was not found [{}]", cloudEvent);
                }
            }
            case DELETED -> {
                ReportTemplateUpdateMsg reportTemplateUpdateMsg = EdgeMsgConstructorUtils.constructReportTemplateDeleteMsg(reportTemplateId);
                return UplinkMsg.newBuilder()
                        .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                        .addReportTemplateUpdateMsg(reportTemplateUpdateMsg).build();
            }
        }
        return null;
    }

    @Override
    public CloudEventType getCloudEventType() {
        return CloudEventType.REPORT_TEMPLATE;
    }

    private void pushReportTemplateCreatedEventToRuleEngine(TenantId tenantId, ReportTemplateId reportTemplateId) {
        ReportTemplate reportTemplate = edgeCtx.getReportTemplateService().findReportTemplateById(tenantId, reportTemplateId);
        pushReportTemplateEventToRuleEngine(tenantId, reportTemplate, ScMsgType.ENTITY_CREATED);
    }

}
