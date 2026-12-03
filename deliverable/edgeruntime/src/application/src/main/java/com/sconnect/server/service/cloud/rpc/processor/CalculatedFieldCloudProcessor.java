// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.gen.edge.v1.CalculatedFieldRequestMsg;
import com.sconnect.server.gen.edge.v1.CalculatedFieldUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.cf.BaseCalculatedFieldProcessor;

import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class CalculatedFieldCloudProcessor extends BaseCalculatedFieldProcessor {

    public ListenableFuture<Void> processCalculatedFieldMsgFromCloud(TenantId tenantId, CalculatedFieldUpdateMsg calculatedFieldUpdateMsg) {
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(new UUID(calculatedFieldUpdateMsg.getIdMSB(), calculatedFieldUpdateMsg.getIdLSB()));
        try {
            cloudSynchronizationManager.getSync().set(true);
            return switch (calculatedFieldUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE, ENTITY_UPDATED_RPC_MESSAGE -> {
                    saveOrUpdateCalculatedFieldFromCloud(tenantId, calculatedFieldId, calculatedFieldUpdateMsg);
                    yield Futures.immediateFuture(null);
                }
                case ENTITY_DELETED_RPC_MESSAGE -> {
                    CalculatedField calculatedField = edgeCtx.getCalculatedFieldService().findById(tenantId, calculatedFieldId);
                    if (calculatedField != null) {
                        edgeCtx.getCalculatedFieldService().deleteCalculatedField(tenantId, calculatedFieldId);
                        pushCalculatedFieldEventToRuleEngine(tenantId, calculatedField, ScMsgType.ENTITY_DELETED);
                    }
                    yield Futures.immediateFuture(null);
                }
                default -> handleUnsupportedMsgType(calculatedFieldUpdateMsg.getMsgType());
            };
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
    }

    private void saveOrUpdateCalculatedFieldFromCloud(TenantId tenantId, CalculatedFieldId calculatedFieldId, CalculatedFieldUpdateMsg calculatedFieldUpdateMsg) {
        Pair<Boolean, Boolean> resultPair = super.saveOrUpdateCalculatedField(tenantId, calculatedFieldId, calculatedFieldUpdateMsg);
        Boolean wasCreated = resultPair.getFirst();
        if (wasCreated) {
            CalculatedField calculatedField = edgeCtx.getCalculatedFieldService().findById(tenantId, calculatedFieldId);
            pushCalculatedFieldEventToRuleEngine(tenantId, calculatedField, ScMsgType.ENTITY_CREATED);
        }
        Boolean calculatedFieldNameWasUpdated = resultPair.getSecond();
        if (calculatedFieldNameWasUpdated) {
            cloudEventService.saveCloudEventAsync(tenantId, CloudEventType.CALCULATED_FIELD, EdgeEventActionType.UPDATED, calculatedFieldId, null, null);
        }
    }

    private void pushCalculatedFieldEventToRuleEngine(TenantId tenantId, CalculatedField calculatedField, ScMsgType msgType) {
        try {
            String calculatedFieldAsString = JacksonUtil.toString(calculatedField);
            pushEntityEventToRuleEngine(tenantId, calculatedField.getId(), null, msgType, calculatedFieldAsString, new ScMsgMetaData());
        } catch (Exception e) {
            log.warn("[{}][{}] Failed to push calculatedField action to rule engine: {}", tenantId, calculatedField.getId(), msgType.name(), e);
        }
    }

    @Override
    public UplinkMsg convertCloudEventToUplink(CloudEvent cloudEvent) {
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(cloudEvent.getEntityId());
        switch (cloudEvent.getAction()) {
            case ADDED, UPDATED -> {
                CalculatedField calculatedField = edgeCtx.getCalculatedFieldService().findById(cloudEvent.getTenantId(), calculatedFieldId);
                if (calculatedField != null) {
                    UpdateMsgType msgType = getUpdateMsgType(cloudEvent.getAction());
                    CalculatedFieldUpdateMsg calculatedFieldUpdateMsg = EdgeMsgConstructorUtils.constructCalculatedFieldUpdatedMsg(msgType, calculatedField);
                    UplinkMsg.Builder builder = UplinkMsg.newBuilder()
                            .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                            .addCalculatedFieldUpdateMsg(calculatedFieldUpdateMsg);

                    return builder.build();
                } else {
                    log.info("Skipping event as calculatedField was not found [{}]", cloudEvent);
                }
            }
            case DELETED -> {
                CalculatedFieldUpdateMsg calculatedFieldUpdateMsg = EdgeMsgConstructorUtils.constructCalculatedFieldDeleteMsg(calculatedFieldId);
                return UplinkMsg.newBuilder()
                        .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                        .addCalculatedFieldUpdateMsg(calculatedFieldUpdateMsg).build();
            }
        }
        return null;
    }

    public UplinkMsg convertCalculatedFieldRequestEventToUplink(CloudEvent cloudEvent) {
        EntityId entityId = EntityIdFactory.getByCloudEventTypeAndUuid(cloudEvent.getType(), cloudEvent.getEntityId());
        CalculatedFieldRequestMsg calculatedFieldRequestMsg = CalculatedFieldRequestMsg.newBuilder()
                .setEntityIdMSB(entityId.getId().getMostSignificantBits())
                .setEntityIdLSB(entityId.getId().getLeastSignificantBits())
                .setEntityType(entityId.getEntityType().name())
                .build();
        UplinkMsg.Builder builder = UplinkMsg.newBuilder()
                .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                .addCalculatedFieldRequestMsg(calculatedFieldRequestMsg);
        return builder.build();
    }

    @Override
    public CloudEventType getCloudEventType() {
        return CloudEventType.CALCULATED_FIELD;
    }

}
