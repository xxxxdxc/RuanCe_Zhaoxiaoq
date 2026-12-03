// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors.app;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ProcessFailureStrategy;
import com.sconnect.server.actors.ScActor;
import com.sconnect.server.actors.ScActorCtx;
import com.sconnect.server.actors.ScActorException;
import com.sconnect.server.actors.ScActorId;
import com.sconnect.server.actors.ScActorRef;
import com.sconnect.server.actors.ScEntityActorId;
import com.sconnect.server.actors.ScEntityTypeActorIdPredicate;
import com.sconnect.server.actors.device.SessionTimeoutCheckMsg;
import com.sconnect.server.actors.service.ContextAwareActor;
import com.sconnect.server.actors.service.ContextBasedCreator;
import com.sconnect.server.actors.service.DefaultActorService;
import com.sconnect.server.actors.tenant.TenantActor;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.TenantProfileId;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.common.msg.aware.TenantAwareMsg;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.queue.PartitionChangeMsg;
import com.sconnect.server.common.msg.queue.QueueToRuleEngineMsg;
import com.sconnect.server.common.msg.queue.RuleEngineException;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.dao.tenant.TenantService;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

@Slf4j
public class AppActor extends ContextAwareActor {

    private final TenantService tenantService;
    private final Set<TenantId> deletedTenants;
    private volatile boolean ruleChainsInitialized;

    private AppActor(ActorSystemContext systemContext) {
        super(systemContext);
        this.tenantService = systemContext.getTenantService();
        this.deletedTenants = new HashSet<>();
    }

    @Override
    public void init(ScActorCtx ctx) throws ScActorException {
        super.init(ctx);
        if (systemContext.getServiceInfoProvider().isService(ServiceType.SC_CORE)) {
            systemContext.schedulePeriodicMsgWithDelay(ctx, SessionTimeoutCheckMsg.instance(),
                    systemContext.getSessionReportTimeout(), systemContext.getSessionReportTimeout());
        }
    }

    @Override
    protected boolean doProcess(ScActorMsg msg) {
        if (!ruleChainsInitialized) {
            if (MsgType.APP_INIT_MSG.equals(msg.getMsgType())) {
                initTenantActors();
                ruleChainsInitialized = true;
            } else {
                if (!msg.getMsgType().isIgnoreOnStart()) {
                    log.warn("Attempt to initialize Rule Chains by unexpected message: {}", msg);
                }
                return true;
            }
        }
        switch (msg.getMsgType()) {
            case APP_INIT_MSG:
                break;
            case PARTITION_CHANGE_MSG:
                onPartitionChangeMsg((PartitionChangeMsg) msg);
                break;
            case CF_PARTITIONS_CHANGE_MSG:
            case CF_STATE_PARTITION_RESTORE_MSG:
                ctx.broadcastToChildren(msg, true);
                break;
            case COMPONENT_LIFE_CYCLE_MSG:
                onComponentLifecycleMsg((ComponentLifecycleMsg) msg);
                break;
            case CF_ENTITY_ACTION_EVENT_MSG:
                forwardToTenantActor((TenantAwareMsg) msg, true);
                break;
            case QUEUE_TO_RULE_ENGINE_MSG:
                onQueueToRuleEngineMsg((QueueToRuleEngineMsg) msg);
                break;
            case TRANSPORT_TO_DEVICE_ACTOR_MSG:
                forwardToTenantActor((TenantAwareMsg) msg, false);
                break;
            case DEVICE_ATTRIBUTES_UPDATE_TO_DEVICE_ACTOR_MSG:
            case DEVICE_CREDENTIALS_UPDATE_TO_DEVICE_ACTOR_MSG:
            case DEVICE_NAME_OR_TYPE_UPDATE_TO_DEVICE_ACTOR_MSG:
            case DEVICE_EDGE_UPDATE_TO_DEVICE_ACTOR_MSG:
            case DEVICE_RPC_REQUEST_TO_DEVICE_ACTOR_MSG:
            case DEVICE_RPC_RESPONSE_TO_DEVICE_ACTOR_MSG:
            case SERVER_RPC_RESPONSE_TO_DEVICE_ACTOR_MSG:
            case REMOVE_RPC_TO_DEVICE_ACTOR_MSG:
                forwardToTenantActor((TenantAwareMsg) msg, true);
                break;
            case SESSION_TIMEOUT_MSG:
                ctx.broadcastToChildrenByType(msg, EntityType.TENANT);
                break;
            case CF_CACHE_INIT_MSG:
            case CF_STATE_RESTORE_MSG:
                //TODO: use priority from the message body. For example, messages about CF lifecycle are important and Device lifecycle are not.
                //      same for the Linked telemetry.
                forwardToTenantActor((ToCalculatedFieldSystemMsg) msg, true);
                break;
            case CF_TELEMETRY_MSG:
            case CF_LINKED_TELEMETRY_MSG:
                forwardToTenantActor((ToCalculatedFieldSystemMsg) msg, false);
                break;
            default:
                return false;
        }
        return true;
    }

    private void initTenantActors() {
        log.info("Starting main system actor.");
        try {
            if (systemContext.isTenantComponentsInitEnabled()) {
                PageDataIterable<Tenant> tenantIterator = new PageDataIterable<>(tenantService::findTenants, ENTITY_PACK_LIMIT);
                for (Tenant tenant : tenantIterator) {
                    log.debug("[{}] Creating tenant actor", tenant.getId());
                    getOrCreateTenantActor(tenant.getId()).ifPresentOrElse(tenantActor -> {
                        log.debug("[{}] Tenant actor created.", tenant.getId());
                    }, () -> {
                        log.debug("[{}] Skipped actor creation", tenant.getId());
                    });
                }
            }
            log.info("Main system actor started.");
        } catch (Exception e) {
            log.warn("Unknown failure", e);
        }
    }

    private void onQueueToRuleEngineMsg(QueueToRuleEngineMsg msg) {
        if (TenantId.SYS_TENANT_ID.equals(msg.getTenantId())) {
            msg.getMsg().getCallback().onFailure(new RuleEngineException("Message has system tenant id!"));
        } else {
            getOrCreateTenantActor(msg.getTenantId()).ifPresentOrElse(actor -> {
                actor.tell(msg);
            }, () -> msg.getMsg().getCallback().onSuccess());
        }
    }

    private void onComponentLifecycleMsg(ComponentLifecycleMsg msg) {
        ScActorRef target = null;
        if (TenantId.SYS_TENANT_ID.equals(msg.getTenantId())) {
            if (systemContext.isTenantComponentsInitEnabled()) {
                if (msg.getEntityId() instanceof TenantProfileId tenantProfileId) {
                    tenantService.findTenantIdsByTenantProfileId(tenantProfileId).forEach(tenantId -> {
                        getOrCreateTenantActor(tenantId).ifPresentOrElse(tenantActor -> {
                            log.debug("[{}] Sending component lifecycle msg for tenant.", tenantId);
                            tenantActor.tellWithHighPriority(msg);
                        }, () -> {
                            log.debug("Ignoring component lifecycle msg for tenant {} because it is not managed by this service", tenantId);
                        });
                    });
                }
            }
            if (!msg.getEntityId().getEntityType().isOneOf(EntityType.TENANT_PROFILE, EntityType.SC_RESOURCE, EntityType.USER)) {
                log.warn("Message has system tenant id: {}", msg);
            }
        } else {
            if (EntityType.TENANT.equals(msg.getEntityId().getEntityType())) {
                TenantId tenantId = TenantId.fromUUID(msg.getEntityId().getId());
                if (msg.getEvent() == ComponentLifecycleEvent.DELETED) {
                    log.info("[{}] Handling tenant deleted notification: {}", msg.getTenantId(), msg);
                    deletedTenants.add(tenantId);
                    ctx.stop(new ScEntityActorId(tenantId));
                    return;
                }
            }
            target = getOrCreateTenantActor(msg.getTenantId()).orElseGet(() -> {
                log.debug("Ignoring component lifecycle msg for tenant {} because it is not managed by this service", msg.getTenantId());
                return null;
            });
        }
        if (target != null) {
            target.tellWithHighPriority(msg);
        } else {
            log.debug("[{}] Invalid component lifecycle msg: {}", msg.getTenantId(), msg);
        }
    }

    private void forwardToTenantActor(TenantAwareMsg msg, boolean priority) {
        getOrCreateTenantActor(msg.getTenantId()).ifPresentOrElse(tenantActor -> {
            if (priority) {
                tenantActor.tellWithHighPriority(msg);
            } else {
                tenantActor.tell(msg);
            }
        }, () -> {
            msg.getCallback().onSuccess();
        });
    }

    private void onPartitionChangeMsg(PartitionChangeMsg msg) {
        if (msg.isForAllTenants()) {
            ctx.broadcastToChildren(msg, true);
        } else {
            ctx.broadcastToChildren(msg, new ScEntityTypeActorIdPredicate(EntityType.TENANT) {
                @Override
                protected boolean testEntityId(EntityId entityId) {
                    return super.testEntityId(entityId) && msg.isAffected((TenantId) entityId);
                }
            }, true);
        }
    }

    private Optional<ScActorRef> getOrCreateTenantActor(TenantId tenantId) {
        if (deletedTenants.contains(tenantId)) {
            return Optional.empty();
        }
        return Optional.ofNullable(ctx.getOrCreateChildActor(new ScEntityActorId(tenantId),
                () -> DefaultActorService.TENANT_DISPATCHER_NAME,
                () -> new TenantActor.ActorCreator(systemContext, tenantId),
                () -> true));
    }

    @Override
    public ProcessFailureStrategy onProcessFailure(ScActorMsg msg, Throwable t) {
        log.error("Failed to process msg: {}", msg, t);
        return doProcessFailure(t);
    }

    public static class ActorCreator extends ContextBasedCreator {

        public ActorCreator(ActorSystemContext context) {
            super(context);
        }

        @Override
        public ScActorId createActorId() {
            return new ScEntityActorId(TenantId.SYS_TENANT_ID);
        }

        @Override
        public ScActor createActor() {
            return new AppActor(context);
        }

    }

}
