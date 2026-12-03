// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.report;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.external.ScAbstractExternalNode;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.blob.BlobEntity;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.dashboardreport.DashboardReportConfig;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.nio.ByteBuffer;
import java.util.UUID;

@RuleNode(
        type = ComponentType.ACTION,
        name = "generate dashboard report",
        configClazz = ScGenerateReportNodeConfiguration.class,
        nodeDescription = "Generates dashboard report",
        nodeDetails = "Generates dashboard based reports.",
        configDirective = "scActionNodeGenerateDashboardReportConfig",
        icon = "description",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/generate-dashboard-report/"
)
public class ScGenerateReportNode extends ScAbstractExternalNode {

    private static final String ATTACHMENTS = "attachments";

    private ScGenerateReportNodeConfiguration config;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        super.init(ctx);
        this.config = ScNodeUtils.convert(configuration, ScGenerateReportNodeConfiguration.class);
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        DashboardReportConfig reportConfig;
        try {
            if (this.config.isUseReportConfigFromMessage()) {
                try {
                    JsonNode msgJson = JacksonUtil.toJsonNode(msg.getData());
                    JsonNode reportConfigJson = msgJson.get("reportConfig");
                    reportConfig = JacksonUtil.treeToValue(reportConfigJson, DashboardReportConfig.class);
                } catch (Exception e) {
                    throw new RuntimeException("Incoming message doesn't contain valid reportConfig JSON configuration!", e);
                }
            } else {
                reportConfig = this.config.getReportConfig();
            }
            String reportsServerEndpointUrl = null;
            if (!this.config.isUseSystemReportsServer()) {
                reportsServerEndpointUrl = this.config.getReportsServerEndpointUrl();
            }

            var scMsg = ackIfNeeded(ctx, msg);

            ctx.getPeContext().getDashboardReportService().generateReport(
                    ctx.getTenantId(),
                    reportConfig,
                    reportsServerEndpointUrl,
                    reportData -> {
                        User user = ctx.getUserService().findUserById(ctx.getTenantId(), new UserId(UUID.fromString(reportConfig.getUserId())));
                        BlobEntity reportBlobEntity = new BlobEntity();
                        reportBlobEntity.setData(ByteBuffer.wrap(reportData.getData()));
                        reportBlobEntity.setContentType(reportData.getContentType());
                        reportBlobEntity.setName(reportData.getName());
                        reportBlobEntity.setType("report");
                        reportBlobEntity.setTenantId(user.getTenantId());
                        reportBlobEntity.setCustomerId(user.getCustomerId());
                        reportBlobEntity = ctx.getPeContext().getBlobEntityService().saveBlobEntity(reportBlobEntity);
                        ScMsgMetaData metaData = scMsg.getMetaData().copy();
                        String attachments = metaData.getValue(ATTACHMENTS);
                        if (!StringUtils.isEmpty(attachments)) {
                            attachments += "," + reportBlobEntity.getId().toString();
                        } else {
                            attachments = reportBlobEntity.getId().toString();
                        }
                        metaData.putValue(ATTACHMENTS, attachments);
                        ScMsg newMsg = scMsg.transform()
                                .metaData(metaData)
                                .build();
                        tellSuccess(ctx, newMsg);
                    },
                    throwable -> tellFailure(ctx, scMsg, throwable)
            );
        } catch (Throwable t) {
            ctx.tellFailure(msg, t);
        }
    }

}
