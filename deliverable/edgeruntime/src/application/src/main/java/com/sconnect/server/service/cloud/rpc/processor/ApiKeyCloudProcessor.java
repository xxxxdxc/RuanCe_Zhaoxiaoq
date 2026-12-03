// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.id.ApiKeyId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.pat.ApiKey;
import com.sconnect.server.gen.edge.v1.ApiKeyUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.apikey.BaseApiKeyProcessor;

import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class ApiKeyCloudProcessor extends BaseApiKeyProcessor {

    public ListenableFuture<Void> processApiKeyMsgFromCloud(TenantId tenantId, ApiKeyUpdateMsg apiKeyUpdateMsg) {
        ApiKeyId apiKeyId = new ApiKeyId(new UUID(apiKeyUpdateMsg.getIdMSB(), apiKeyUpdateMsg.getIdLSB()));
        try {
            cloudSynchronizationManager.getSync().set(true);
            return switch (apiKeyUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE, ENTITY_UPDATED_RPC_MESSAGE -> {
                    boolean created = saveOrUpdateApiKey(tenantId, apiKeyId, apiKeyUpdateMsg);
                    if (created) {
                        ApiKey apiKey = edgeCtx.getApiKeyService().findApiKeyById(tenantId, apiKeyId);
                        if (apiKey != null) {
                            pushEntityEventToRuleEngine(tenantId, null, apiKey, ScMsgType.ENTITY_CREATED);
                        }
                    }
                    yield Futures.immediateFuture(null);
                }
                case ENTITY_DELETED_RPC_MESSAGE -> {
                    deleteApiKey(tenantId, null, apiKeyId);
                    yield Futures.immediateFuture(null);
                }
                default -> handleUnsupportedMsgType(apiKeyUpdateMsg.getMsgType());
            };
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
    }

    @Override
    public UplinkMsg convertCloudEventToUplink(CloudEvent cloudEvent) {
        ApiKeyId apiKeyId = new ApiKeyId(cloudEvent.getEntityId());
        switch (cloudEvent.getAction()) {
            case ADDED, UPDATED -> {
                ApiKey apiKey = edgeCtx.getApiKeyService().findApiKeyById(cloudEvent.getTenantId(), apiKeyId);
                if (apiKey != null) {
                    UpdateMsgType msgType = getUpdateMsgType(cloudEvent.getAction());
                    ApiKeyUpdateMsg apiKeyUpdateMsg = EdgeMsgConstructorUtils.constructApiKeyUpdatedMsg(msgType, apiKey);
                    return UplinkMsg.newBuilder()
                            .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                            .addApiKeyUpdateMsg(apiKeyUpdateMsg)
                            .build();
                } else {
                    log.info("Skipping event as ApiKey was not found [{}]", cloudEvent);
                }
            }
            case DELETED -> {
                ApiKeyUpdateMsg apiKeyUpdateMsg = EdgeMsgConstructorUtils.constructApiKeyDeleteMsg(apiKeyId);
                return UplinkMsg.newBuilder()
                        .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                        .addApiKeyUpdateMsg(apiKeyUpdateMsg)
                        .build();
            }
        }
        return null;
    }

    @Override
    public CloudEventType getCloudEventType() {
        return CloudEventType.API_KEY;
    }

}
