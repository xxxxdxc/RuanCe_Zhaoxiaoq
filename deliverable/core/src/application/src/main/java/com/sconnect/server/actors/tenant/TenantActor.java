// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors.tenant;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ProcessFailureStrategy;
import com.sconnect.server.actors.ScActor;
import com.sconnect.server.actors.ScActorCtx;
import com.sconnect.server.actors.ScActorException;
import com.sconnect.server.actors.ScActorId;
import com.sconnect.server.actors.ScActorNotRegisteredException;
import com.sconnect.server.actors.ScActorRef;
import com.sconnect.server.actors.ScEntityActorId;
import com.sconnect.server.actors.ScEntityTypeActorIdPredicate;
import com.sconnect.server.actors.ScStringActorId;
import com.sconnect.server.actors.calculatedField.CalculatedFieldManagerActorCreator;
import com.sconnect.server.actors.calculatedField.CalculatedFieldStateRestoreMsg;
import com.sconnect.server.actors.device.DeviceActorCreator;
import com.sconnect.server.actors.ruleChain.RuleChainManagerActor;
import com.sconnect.server.actors.service.ContextBasedCreator;
import com.sconnect.server.actors.service.DefaultActorService;
import com.sconnect.server.common.data.ApiUsageState;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.data.rule.RuleChain;
import com.sconnect.server.common.data.rule.RuleChainType;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.ScActorStopReason;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.common.msg.aware.DeviceAwareMsg;
import com.sconnect.server.common.msg.aware.RuleChainAwareMsg;
import com.sconnect.server.common.msg.aware.TenantAwareMsg;
import com.sconnect.server.common.msg.cf.CalculatedFieldCacheInitMsg;
import com.sconnect.server.common.msg.cf.CalculatedFieldEntityLifecycleMsg;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.queue.PartitionChangeMsg;
import com.sconnect.server.common.msg.queue.QueueToRuleEngineMsg;
import com.sconnect.server.common.msg.queue.RuleEngineException;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.rule.engine.DeviceDeleteMsg;
import com.sconnect.server.service.transport.msg.TransportToDeviceActorMsgWrapper;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public class TenantActor extends RuleChainManagerActor {

    private boolean isRuleEngine;
    private boolean isCore;
    private ApiUsageState apiUsageState;
    private Set<DeviceId> deletedDevices;
    private ScActorRef cfActor;

    private TenantActor(ActorSystemContext systemContext, TenantId tenantId) {
        super(systemContext, tenantId);
        this.deletedDevices = new HashSet<>();
    }

    boolean cantFindTenant = false;

    @Override
    public void init(ScActorCtx ctx) throws ScActorException {
        super.init(ctx);
        log.debug("[{}] Starting tenant actor.", tenantId);
        try {
            Tenant tenant = systemContext.getTenantService().findTenantById(tenantId);
            if (tenant == null) {
                cantFindTenant = true;
                log.info("[{}] Started tenant actor for missing tenant.", tenantId);
            } else {
                isCore = systemContext.getServiceInfoProvider().isService(ServiceType.SC_CORE);
                isRuleEngine = systemContext.getServiceInfoProvider().isService(ServiceType.SC_RULE_ENGINE);
                if (isRuleEngine) {
                    if (systemContext.getPartitionService().isManagedByCurrentService(tenantId)) {
                        try {
                            //TODO: IM - extend API usage to have CF Exec Enabled? Not in 4.0;
                            cfActor = ctx.getOrCreateChildActor(new ScStringActorId("CFM|" + tenantId),
                                    () -> DefaultActorService.CF_MANAGER_DISPATCHER_NAME,
                                    () -> new CalculatedFieldManagerActorCreator(systemContext, tenantId),
                                    () -> true);
                            cfActor.tellWithHighPriority(new CalculatedFieldCacheInitMsg(tenantId));
                        } catch (Exception e) {
                            log.info("[{}] Failed to init CF Actor.", tenantId, e);
                        }
                        try {
                            if (getApiUsageState().isReExecEnabled()) {
                                log.debug("[{}] Going to init rule chains", tenantId);
                                initRuleChains();
                            } else {
                                log.info("[{}] Skip init of the rule chains due to API limits", tenantId);
                            }
                        } catch (Exception e) {
                            log.info("Failed to check ApiUsage \"ReExecEnabled\"!!!", e);
                            cantFindTenant = true;
                        }
                    } else {
                        log.info("Tenant {} is not managed by current service, skipping rule chains and cf actor init", tenantId);
                    }
                }
                log.debug("[{}] Tenant actor started.", tenantId);
            }
        } catch (Exception e) {
            log.warn("[{}] Unknown failure", tenantId, e);
//            TODO: throw this in 3.1?
//            throw new ScActorException("Failed to init actor", e);
        }
    }

    @Override
    public void destroy(ScActorStopReason stopReason, Throwable cause) {
        log.info("[{}] Stopping tenant actor.", tenantId);
        if (cfActor != null) {
            ctx.stop(cfActor.getActorId());
            cfActor = null;
        }
    }

    @Override
    protected boolean doProcess(ScActorMsg msg) {
        if (cantFindTenant) {
            log.debug("[{}] Processing message for non-existing tenant: {}", tenantId, msg);
            switch (msg.getMsgType()) {
                case QUEUE_TO_RULE_ENGINE_MSG -> {
                    ((QueueToRuleEngineMsg) msg).getMsg().getCallback().onSuccess();
                }
                case TRANSPORT_TO_DEVICE_ACTOR_MSG -> {
                    ((TransportToDeviceActorMsgWrapper) msg).getCallback().onSuccess();
                }
                case CF_STATE_RESTORE_MSG -> {
                    ((CalculatedFieldStateRestoreMsg) msg).getCallback().onSuccess();
                }
                default -> {
                    if (!log.isDebugEnabled()) {
                        log.info("[{}] Processing message for non-existing tenant: {}", tenantId, msg);
                    }
                }
            }
            return true;
        }
        switch (msg.getMsgType()) {
            case PARTITION_CHANGE_MSG:
                onPartitionChangeMsg((PartitionChangeMsg) msg);
                break;
            case COMPONENT_LIFE_CYCLE_MSG:
                onComponentLifecycleMsg((ComponentLifecycleMsg) msg);
                break;
            case CF_ENTITY_ACTION_EVENT_MSG:
                forwardToCfActor((TenantAwareMsg) msg, true);
                break;
            case QUEUE_TO_RULE_ENGINE_MSG:
                onQueueToRuleEngineMsg((QueueToRuleEngineMsg) msg);
                break;
            case TRANSPORT_TO_DEVICE_ACTOR_MSG:
                onToDeviceActorMsg((DeviceAwareMsg) msg, false);
                break;
            case DEVICE_ATTRIBUTES_UPDATE_TO_DEVICE_ACTOR_MSG:
            case DEVICE_CREDENTIALS_UPDATE_TO_DEVICE_ACTOR_MSG:
            case DEVICE_NAME_OR_TYPE_UPDATE_TO_DEVICE_ACTOR_MSG:
            case DEVICE_EDGE_UPDATE_TO_DEVICE_ACTOR_MSG:
            case DEVICE_RPC_REQUEST_TO_DEVICE_ACTOR_MSG:
            case DEVICE_RPC_RESPONSE_TO_DEVICE_ACTOR_MSG:
            case SERVER_RPC_RESPONSE_TO_DEVICE_ACTOR_MSG:
            case REMOVE_RPC_TO_DEVICE_ACTOR_MSG:
                onToDeviceActorMsg((DeviceAwareMsg) msg, true);
                break;
            case SESSION_TIMEOUT_MSG:
                ctx.broadcastToChildrenByType(msg, EntityType.DEVICE);
                break;
            case RULE_CHAIN_INPUT_MSG:
            case RULE_CHAIN_OUTPUT_MSG:
            case RULE_CHAIN_TO_RULE_CHAIN_MSG:
                onRuleChainMsg((RuleChainAwareMsg) msg);
                break;
            case CF_CACHE_INIT_MSG:
            case CF_STATE_RESTORE_MSG:
            case CF_PARTITIONS_CHANGE_MSG:
            case CF_STATE_PARTITION_RESTORE_MSG:
                forwardToCfActor((ToCalculatedFieldSystemMsg) msg, true);
                break;
            case CF_TELEMETRY_MSG:
            case CF_LINKED_TELEMETRY_MSG:
                forwardToCfActor((ToCalculatedFieldSystemMsg) msg, false);
                break;
            default:
                return false;
        }
        return true;
    }

    private void forwardToCfActor(TenantAwareMsg msg, boolean priority) {
        if (cfActor == null) {
            if (msg instanceof CalculatedFieldStateRestoreMsg restoreMsg) {
                log.warn("[{}] CF Actor is not initialized. Skipping CF state restore: [{}]", tenantId, restoreMsg.getId());
            } else {
                log.debug("[{}] CF Actor is not initialized. ToCalculatedFieldSystemMsg: [{}]", tenantId, msg);
            }
            msg.getCallback().onSuccess();
            return;
        }
        if (priority) {
            cfActor.tellWithHighPriority(msg);
        } else {
            cfActor.tell(msg);
        }
    }

    private boolean isMyPartition(EntityId entityId) {
        return systemContext.resolve(ServiceType.SC_CORE, tenantId, entityId).isMyPartition();
    }

    private void onQueueToRuleEngineMsg(QueueToRuleEngineMsg msg) {
        if (!isRuleEngine) {
            log.warn("RECEIVED INVALID MESSAGE: {}", msg);
            return;
        }
        ScMsg scMsg = msg.getMsg();
        if (getApiUsageState().isReExecEnabled()) {
            if (scMsg.getRuleChainId() == null) {
                if (getRootChainActor() != null) {
                    getRootChainActor().tell(msg);
                } else {
                    scMsg.getCallback().onFailure(new RuleEngineException("No Root Rule Chain available!"));
                    log.info("[{}] No Root Chain: {}", tenantId, msg);
                }
            } else {
                try {
                    ctx.tell(new ScEntityActorId(scMsg.getRuleChainId()), msg);
                } catch (ScActorNotRegisteredException ex) {
                    log.trace("Received message for non-existing rule chain: [{}]", scMsg.getRuleChainId());
                    //TODO: 3.1 Log it to dead letters queue;
                    scMsg.getCallback().onSuccess();
                }
            }
        } else {
            log.trace("[{}] Ack message because Rule Engine is disabled", tenantId);
            scMsg.getCallback().onSuccess();
        }
    }

    private void onRuleChainMsg(RuleChainAwareMsg msg) {
        if (getApiUsageState().isReExecEnabled()) {
            getOrCreateActor(msg.getRuleChainId()).tell(msg);
        }
    }

    private void onToDeviceActorMsg(DeviceAwareMsg msg, boolean priority) {
        if (!isCore) {
            log.warn("RECEIVED INVALID MESSAGE: {}", msg);
        }
        if (deletedDevices.contains(msg.getDeviceId())) {
            log.debug("RECEIVED MESSAGE FOR DELETED DEVICE: {}", msg);
            return;
        }
        ScActorRef deviceActor = getOrCreateDeviceActor(msg.getDeviceId());
        if (priority) {
            deviceActor.tellWithHighPriority(msg);
        } else {
            deviceActor.tell(msg);
        }
    }

    private void onPartitionChangeMsg(PartitionChangeMsg msg) {
        ServiceType serviceType = msg.getServiceType();
        if (ServiceType.SC_RULE_ENGINE.equals(serviceType)) {
            if (systemContext.getPartitionService().isManagedByCurrentService(tenantId)) {
                if (cfActor == null) {
                    try {
                        //TODO: IM - extend API usage to have CF Exec Enabled? Not in 4.0;
                        cfActor = ctx.getOrCreateChildActor(new ScStringActorId("CFM|" + tenantId),
                                () -> DefaultActorService.CF_MANAGER_DISPATCHER_NAME,
                                () -> new CalculatedFieldManagerActorCreator(systemContext, tenantId),
                                () -> true);
                        cfActor.tellWithHighPriority(new CalculatedFieldCacheInitMsg(tenantId));
                    } catch (Exception e) {
                        log.info("[{}] Failed to init CF Actor.", tenantId, e);
                    }
                }
                if (!ruleChainsInitialized && getApiUsageState().isReExecEnabled()) {
                    log.info("Tenant {} is now managed by this service, initializing rule chains", tenantId);
                    initRuleChains();
                }
            } else {
                if (cfActor != null) {
                    ctx.stop(cfActor.getActorId());
                    cfActor = null;
                }
                if (ruleChainsInitialized) {
                    log.info("Tenant {} is no longer managed by this service, stopping rule chains", tenantId);
                    destroyRuleChains();
                }
                return;
            }

            //To Rule Chain Actors
            broadcast(msg);
        } else if (ServiceType.SC_CORE.equals(serviceType)) {
            List<ScActorId> deviceActorIds = ctx.filterChildren(new ScEntityTypeActorIdPredicate(EntityType.DEVICE) {
                @Override
                protected boolean testEntityId(EntityId entityId) {
                    return super.testEntityId(entityId) && !isMyPartition(entityId);
                }
            });
            deviceActorIds.forEach(id -> ctx.stop(id));
        }
    }

    private void onComponentLifecycleMsg(ComponentLifecycleMsg msg) {
        EntityType entityType = msg.getEntityId().getEntityType();
        if (entityType.equals(EntityType.API_USAGE_STATE)) {
            ApiUsageState old = getApiUsageState();
            apiUsageState = new ApiUsageState(systemContext.getApiUsageStateService().getApiUsageState(tenantId));
            // Rule chains are initialized only on the rule engine service that manages the tenant, with the same checks
            // (isRuleEngine, isManagedByCurrentService, isReExecEnabled) as in init() and onPartitionChangeMsg()
            if (isRuleEngine) {
                if (old.isReExecEnabled() && !apiUsageState.isReExecEnabled()) {
                    log.info("[{}] Received API state update. Going to DISABLE Rule Engine execution.", tenantId);
                    destroyRuleChains();
                } else if (!old.isReExecEnabled() && apiUsageState.isReExecEnabled()
                        && systemContext.getPartitionService().isManagedByCurrentService(tenantId)) {
                    log.info("[{}] Received API state update. Going to ENABLE Rule Engine execution.", tenantId);
                    initRuleChains();
                }
            }
        }
        if (msg.getEntityId().getEntityType() == EntityType.DEVICE && ComponentLifecycleEvent.DELETED == msg.getEvent() && isMyPartition(msg.getEntityId())) {
            DeviceId deviceId = (DeviceId) msg.getEntityId();
            onToDeviceActorMsg(new DeviceDeleteMsg(tenantId, deviceId), true);
            deletedDevices.add(deviceId);
        }
        if (isRuleEngine) {
            if (ruleChainsInitialized && !(entityType.equals(EntityType.INTEGRATION) || entityType.equals(EntityType.CONVERTER))) {
                ScActorRef target = getEntityActorRef(msg.getEntityId());
                if (target != null) {
                    if (entityType == EntityType.RULE_CHAIN) {
                        RuleChain ruleChain = systemContext.getRuleChainService().
                                findRuleChainById(tenantId, new RuleChainId(msg.getEntityId().getId()));
                        if (ruleChain != null && RuleChainType.CORE.equals(ruleChain.getType())) {
                            visit(ruleChain, target);
                        }
                    }
                    target.tellWithHighPriority(msg);
                } else {
                    log.debug("[{}] Invalid component lifecycle msg: {}", tenantId, msg);
                }
            }
            if (cfActor != null) {
                if (msg.getEntityId().getEntityType().isOneOf(EntityType.CALCULATED_FIELD, EntityType.DEVICE, EntityType.ASSET, EntityType.CUSTOMER, EntityType.TENANT_PROFILE)) {
                    cfActor.tellWithHighPriority(new CalculatedFieldEntityLifecycleMsg(tenantId, msg));
                }
            }
        }
    }

    private ScActorRef getOrCreateDeviceActor(DeviceId deviceId) {
        return ctx.getOrCreateChildActor(new ScEntityActorId(deviceId),
                () -> DefaultActorService.DEVICE_DISPATCHER_NAME,
                () -> new DeviceActorCreator(systemContext, tenantId, deviceId),
                () -> true);
    }

    private ApiUsageState getApiUsageState() {
        if (apiUsageState == null) {
            apiUsageState = new ApiUsageState(systemContext.getApiUsageStateService().getApiUsageState(tenantId));
        }
        return apiUsageState;
    }

    @Override
    public ProcessFailureStrategy onProcessFailure(ScActorMsg msg, Throwable t) {
        log.error("[{}] Failed to process msg: {}", tenantId, msg, t);
        return doProcessFailure(t);
    }

    public static class ActorCreator extends ContextBasedCreator {

        private final TenantId tenantId;

        public ActorCreator(ActorSystemContext context, TenantId tenantId) {
            super(context);
            this.tenantId = tenantId;
        }

        @Override
        public ScActorId createActorId() {
            return new ScEntityActorId(tenantId);
        }

        @Override
        public ScActor createActor() {
            return new TenantActor(context, tenantId);
        }

    }

}
