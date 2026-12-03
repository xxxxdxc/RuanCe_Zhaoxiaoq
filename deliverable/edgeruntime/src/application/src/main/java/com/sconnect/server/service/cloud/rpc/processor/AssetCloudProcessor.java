// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.dao.asset.BaseAssetService;
import com.sconnect.server.gen.edge.v1.AssetUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.asset.BaseAssetProcessor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class AssetCloudProcessor extends BaseAssetProcessor {

    public ListenableFuture<Void> processAssetMsgFromCloud(TenantId tenantId, AssetUpdateMsg assetUpdateMsg) throws SconnectException {
        AssetId assetId = new AssetId(new UUID(assetUpdateMsg.getIdMSB(), assetUpdateMsg.getIdLSB()));
        try {
            cloudSynchronizationManager.getSync().set(true);
            return switch (assetUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE, ENTITY_UPDATED_RPC_MESSAGE -> {
                    Pair<Boolean, Boolean> limitReachedCreated = saveOrUpdateAssetFromCloud(tenantId, assetId, assetUpdateMsg);
                    boolean limitReached = limitReachedCreated.getFirst();
                    if (limitReached) {
                        yield Futures.immediateFuture(null);
                    }
                    boolean created = limitReachedCreated.getSecond();
                    if (created) {
                        List<ListenableFuture<Void>> futures = new ArrayList<>();

                        futures.add(requestForAdditionalData(tenantId, assetId));
                        futures.add(requestForCalculatedFieldData(tenantId, assetId));

                        yield Futures.transform(Futures.allAsList(futures), voids -> null, dbCallbackExecutorService);
                    }
                    yield Futures.immediateFuture(null);
                }
                case ENTITY_DELETED_RPC_MESSAGE -> {
                    assetCreationLock.lock();
                    try {
                        if (assetUpdateMsg.hasEntityGroupIdMSB() && assetUpdateMsg.hasEntityGroupIdLSB()) {
                            UUID entityGroupUUID = safeGetUUID(assetUpdateMsg.getEntityGroupIdMSB(),
                                    assetUpdateMsg.getEntityGroupIdLSB());
                            EntityGroupId entityGroupId =
                                    new EntityGroupId(entityGroupUUID);
                            edgeCtx.getEntityGroupService().removeEntityFromEntityGroup(tenantId, entityGroupId, assetId);
                            yield removeEntityIfInSingleAllGroup(tenantId, assetId, () -> edgeCtx.getAssetService().deleteAsset(tenantId, assetId));
                        } else {
                            deleteAsset(tenantId, assetId);
                        }
                        yield Futures.immediateFuture(null);
                    } finally {
                        assetCreationLock.unlock();
                    }
                }
                default -> handleUnsupportedMsgType(assetUpdateMsg.getMsgType());
            };
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
    }

    private Pair<Boolean, Boolean> saveOrUpdateAssetFromCloud(TenantId tenantId, AssetId assetId, AssetUpdateMsg assetUpdateMsg) throws SconnectException {
        boolean created;
        Pair<Boolean, Boolean> resultPair = super.saveOrUpdateAsset(tenantId, assetId, assetUpdateMsg);
        created = resultPair.getFirst();
        if (created) {
            pushAssetCreatedEventToRuleEngine(tenantId, assetId);
        }
        Boolean assetNameUpdated = resultPair.getSecond();
        if (assetNameUpdated) {
            cloudEventService.saveCloudEventAsync(tenantId, CloudEventType.ASSET, EdgeEventActionType.UPDATED, assetId, null, null);
        }
        return Pair.of(false, created);
    }

    private void pushAssetCreatedEventToRuleEngine(TenantId tenantId, AssetId assetId) {
        Asset asset = edgeCtx.getAssetService().findAssetById(tenantId, assetId);
        pushEntityEventToRuleEngine(tenantId, asset, ScMsgType.ENTITY_CREATED);
    }

    @Override
    public UplinkMsg convertCloudEventToUplink(CloudEvent cloudEvent) {
        AssetId assetId = new AssetId(cloudEvent.getEntityId());
        EntityGroupId entityGroupId = cloudEvent.getEntityGroupId() != null ? new EntityGroupId(cloudEvent.getEntityGroupId()) : null;
        switch (cloudEvent.getAction()) {
            case ADDED, UPDATED, ADDED_TO_ENTITY_GROUP -> {
                Asset asset = edgeCtx.getAssetService().findAssetById(cloudEvent.getTenantId(), assetId);
                if (asset != null) {
                    if (BaseAssetService.SC_SERVICE_QUEUE.equals(asset.getType())) {
                        log.debug("Skipping ScServiceQueue asset [{}]", cloudEvent);
                    } else {
                        UpdateMsgType msgType = getUpdateMsgType(cloudEvent.getAction());
                        AssetUpdateMsg assetUpdateMsg = EdgeMsgConstructorUtils.constructAssetUpdatedMsg(msgType, asset, entityGroupId);
                        UplinkMsg.Builder builder = UplinkMsg.newBuilder()
                                .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                                .addAssetUpdateMsg(assetUpdateMsg);
                        if (UpdateMsgType.ENTITY_CREATED_RPC_MESSAGE.equals(msgType)) {
                            AssetProfile assetProfile = edgeCtx.getAssetProfileService().findAssetProfileById(cloudEvent.getTenantId(), asset.getAssetProfileId());
                            builder.addAssetProfileUpdateMsg(EdgeMsgConstructorUtils.constructAssetProfileUpdatedMsg(msgType, assetProfile));
                        }
                        return builder.build();
                    }
                } else {
                    log.debug("Skipping event as asset was not found [{}]", cloudEvent);
                }
            }
            case DELETED, REMOVED_FROM_ENTITY_GROUP -> {
                AssetUpdateMsg assetUpdateMsg = EdgeMsgConstructorUtils.constructAssetDeleteMsg(assetId, entityGroupId);
                return UplinkMsg.newBuilder()
                        .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                        .addAssetUpdateMsg(assetUpdateMsg).build();
            }
        }
        return null;
    }

    @Override
    protected void setCustomerId(TenantId tenantId, CustomerId customerId, Asset asset, AssetUpdateMsg assetUpdateMsg) {
        CustomerId assignedCustomerId = asset.getCustomerId();
        Customer customer = null;
        if (assignedCustomerId != null) {
            customer = edgeCtx.getCustomerService().findCustomerById(tenantId, assignedCustomerId);
        }
        asset.setCustomerId(customer != null ? customer.getId() : null);
    }

    @Override
    public CloudEventType getCloudEventType() {
        return CloudEventType.ASSET;
    }

}
