// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.integration.api.data.DefaultIntegrationDownlinkMsg;
import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.ScMsgCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.dao.integration.IntegrationService;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.transport.TransportProtos.IntegrationDownlinkMsgProto;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.TopicService;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.queue.settings.ScQueueIntegrationExecutorSettings;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DefaultScIntegrationDownlinkService implements ScIntegrationDownlinkService {

    private final PartitionService partitionService;
    private final IntegrationService integrationService;
    private final RemoteIntegrationRpcService remoteRpcService;
    private final ScQueueProducerProvider producerProvider;
    private final ScQueueIntegrationExecutorSettings integrationExecutorSettings;
    private final TopicService topicService;

    @Override
    public void onRuleEngineDownlinkMsg(TenantId tenantId, IntegrationId integrationId, IntegrationDownlinkMsgProto downlinkMsg, ScCallback callback) {
        Integration integration = integrationService.findIntegrationById(tenantId, integrationId);
        if (integration == null) {
            callback.onFailure(new ScNodeException("Integration is missing!"));
        } else if (!integration.isEnabled()) {
            callback.onFailure(new ScNodeException("Integration is disabled!"));
        } else if (integration.isRemote()) {
            onDownlinkToRemoteIntegrationMsg(tenantId, integrationId, downlinkMsg);
            callback.onSuccess();
        } else {
            var producer = producerProvider.getScIntegrationExecutorDownlinkMsgProducer();
            TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_INTEGRATION_EXECUTOR, integration.getType().name(), tenantId, integrationId)
                    .withTopic(topicService.buildTopicName(integrationExecutorSettings.getIntegrationDownlinkTopic(integration.getType())));
            producer.send(tpi, new ScProtoQueueMsg<>(UUID.randomUUID(), ToIntegrationExecutorDownlinkMsg.newBuilder().setDownlinkMsg(downlinkMsg).build()), new ScQueueCallback() {
                @Override
                public void onSuccess(ScQueueMsgMetadata metadata) {
                    callback.onSuccess();
                }

                @Override
                public void onFailure(Throwable t) {
                    callback.onFailure(t);
                }
            });
        }
    }

    @Override
    public void onDownlinkToRemoteIntegrationMsg(IntegrationDownlinkMsgProto msgProto, ScCallback callback) {
        TenantId tenantId = TenantId.fromUUID(new UUID(msgProto.getTenantIdMSB(), msgProto.getTenantIdLSB()));
        IntegrationId integrationId = new IntegrationId(new UUID(msgProto.getIntegrationIdMSB(), msgProto.getIntegrationIdLSB()));
        onDownlinkToRemoteIntegrationMsg(tenantId, integrationId, msgProto);
        callback.onSuccess();
    }

    private void onDownlinkToRemoteIntegrationMsg(TenantId tenantId, IntegrationId integrationId, IntegrationDownlinkMsgProto downlinkMsg) {
        IntegrationDownlinkMsg msg = new DefaultIntegrationDownlinkMsg(tenantId, integrationId,
                ScMsg.fromProto(null, downlinkMsg.getDataProto(), ScMsgCallback.EMPTY), null);
        remoteRpcService.handleRemoteDownlink(msg);
    }

}
