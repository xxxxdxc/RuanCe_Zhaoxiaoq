// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.rule.RuleChain;
import com.sconnect.server.common.data.rule.RuleChainMetaData;
import com.sconnect.server.common.data.rule.RuleChainType;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.RuleChainMetadataUpdateMsg;
import com.sconnect.server.gen.edge.v1.RuleChainUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.rule.BaseRuleChainProcessor;

import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class RuleChainCloudProcessor extends BaseRuleChainProcessor {

    public ListenableFuture<Void> processRuleChainMsgFromCloud(TenantId tenantId, RuleChainUpdateMsg ruleChainUpdateMsg) {
        try {
            cloudSynchronizationManager.getSync().set(true);
            RuleChainId ruleChainId = new RuleChainId(new UUID(ruleChainUpdateMsg.getIdMSB(), ruleChainUpdateMsg.getIdLSB()));
            switch (ruleChainUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE:
                case ENTITY_UPDATED_RPC_MESSAGE:
                    saveOrUpdateRuleChain(tenantId, ruleChainId, ruleChainUpdateMsg);
                    return Futures.immediateFuture(null);
                case ENTITY_DELETED_RPC_MESSAGE:
                    RuleChain ruleChainById = edgeCtx.getRuleChainService().findRuleChainById(tenantId, ruleChainId);
                    if (ruleChainById != null) {
                        edgeCtx.getRuleChainService().deleteRuleChainById(tenantId, ruleChainId);
                    }
                    return Futures.immediateFuture(null);
                case UNRECOGNIZED:
                    return handleUnsupportedMsgType(ruleChainUpdateMsg.getMsgType());
            }
        } catch (Exception e) {
            String errMsg = String.format("Can't process rule chain update msg %s", ruleChainUpdateMsg);
            log.error(errMsg, e);
            return Futures.immediateFailedFuture(new RuntimeException(errMsg, e));
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
        return Futures.immediateFuture(null);
    }

    private void saveOrUpdateRuleChain(TenantId tenantId, RuleChainId ruleChainId, RuleChainUpdateMsg ruleChainUpdateMsg) {
        Pair<Boolean, Boolean> resultPair = saveOrUpdateRuleChain(tenantId, ruleChainId, ruleChainUpdateMsg, RuleChainType.CORE);
        Boolean isRoot = resultPair.getSecond();
        if (isRoot) {
            edgeCtx.getRuleChainService().setRootRuleChain(tenantId, ruleChainId);
        }
    }

    public ListenableFuture<Void> processRuleChainMetadataMsgFromCloud(TenantId tenantId, RuleChainMetadataUpdateMsg ruleChainMetadataUpdateMsg) {
        try {
            cloudSynchronizationManager.getSync().set(true);
            switch (ruleChainMetadataUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE:
                case ENTITY_UPDATED_RPC_MESSAGE:
                    saveOrUpdateRuleChainMetadata(tenantId, ruleChainMetadataUpdateMsg);
                    break;
                case UNRECOGNIZED:
                    return handleUnsupportedMsgType(ruleChainMetadataUpdateMsg.getMsgType());
            }
        } catch (Exception e) {
            String errMsg = String.format("Can't process rule chain metadata update msg %s", ruleChainMetadataUpdateMsg);
            log.error(errMsg, e);
            return Futures.immediateFailedFuture(new RuntimeException(errMsg, e));
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
        return Futures.immediateFuture(null);
    }

    @Override
    public UplinkMsg convertCloudEventToUplink(CloudEvent cloudEvent) {
        RuleChainId ruleChainId = new RuleChainId(cloudEvent.getEntityId());
        UplinkMsg msg = null;
        switch (cloudEvent.getAction()) {
            case ADDED:
            case UPDATED:
                RuleChain ruleChain = edgeCtx.getRuleChainService().findRuleChainById(cloudEvent.getTenantId(), ruleChainId);
                if (ruleChain != null) {
                    UpdateMsgType msgType = getUpdateMsgType(cloudEvent.getAction());
                    RuleChainUpdateMsg ruleChainUpdateMsg = EdgeMsgConstructorUtils.constructRuleChainUpdatedMsg(msgType, ruleChain, ruleChain.isRoot());
                    UplinkMsg.Builder builder = UplinkMsg.newBuilder()
                            .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                            .addRuleChainUpdateMsg(ruleChainUpdateMsg);

                    RuleChainMetaData ruleChainMetaData = edgeCtx.getRuleChainService().loadRuleChainMetaData(cloudEvent.getTenantId(), ruleChainId);
                    RuleChainMetadataUpdateMsg ruleChainMetadataUpdateMsg = EdgeMsgConstructorUtils
                            .constructRuleChainMetadataUpdatedMsg(msgType, ruleChainMetaData, EdgeVersion.V_LATEST);
                    builder.addRuleChainMetadataUpdateMsg(ruleChainMetadataUpdateMsg);

                    msg = builder.build();
                } else {
                    log.info("Skipping event as asset was not found [{}]", cloudEvent);
                }
                break;
            case DELETED:
                msg = UplinkMsg.newBuilder()
                        .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                        .addRuleChainUpdateMsg(EdgeMsgConstructorUtils.constructRuleChainDeleteMsg(ruleChainId))
                        .build();
                break;
        }
        return msg;
    }

    @Override
    public CloudEventType getCloudEventType() {
        return CloudEventType.RULE_CHAIN;
    }

}
