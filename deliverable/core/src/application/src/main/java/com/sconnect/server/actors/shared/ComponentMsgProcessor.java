// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.shared;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActorCtx;
import com.sconnect.server.actors.stats.StatsPersistTick;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.plugin.ComponentLifecycleState;
import com.sconnect.server.common.data.tenant.profile.TenantProfileConfiguration;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.queue.PartitionChangeMsg;
import com.sconnect.server.common.msg.queue.RuleNodeException;

import java.util.concurrent.ScheduledFuture;

@Slf4j
public abstract class ComponentMsgProcessor<T extends EntityId> extends AbstractContextAwareMsgProcessor {

    protected final TenantId tenantId;
    protected final T entityId;
    protected ComponentLifecycleState state;

    protected ComponentMsgProcessor(ActorSystemContext systemContext, TenantId tenantId, T id) {
        super(systemContext);
        this.tenantId = tenantId;
        this.entityId = id;
    }

    protected TenantProfileConfiguration getTenantProfileConfiguration() {
        return systemContext.getTenantProfileCache().get(tenantId).getProfileData().getConfiguration();
    }

    public abstract String getComponentName();

    public abstract void start(ScActorCtx context) throws Exception;

    public abstract void stop(ScActorCtx context) throws Exception;

    public abstract void onPartitionChangeMsg(PartitionChangeMsg msg) throws Exception;

    public void onCreated(ScActorCtx context) throws Exception {
        start(context);
    }

    public void onUpdate(ScActorCtx context) throws Exception {
        restart(context);
    }

    public void onActivate(ScActorCtx context) throws Exception {
        restart(context);
    }

    public void onSuspend(ScActorCtx context) throws Exception {
        stop(context);
    }

    public void onStop(ScActorCtx context) throws Exception {
        stop(context);
    }

    private void restart(ScActorCtx context) throws Exception {
        stop(context);
        start(context);
    }

    public ScheduledFuture<?> scheduleStatsPersistTick(ScActorCtx context, long statsPersistFrequency) {
        return schedulePeriodicMsgWithDelay(context, StatsPersistTick.INSTANCE, statsPersistFrequency, statsPersistFrequency);
    }

    protected boolean checkMsgValid(ScMsg scMsg) {
        var valid = scMsg.isValid();
        if (!valid) {
            if (log.isTraceEnabled()) {
                log.trace("Skip processing of message: {} because it is no longer valid!", scMsg);
            }
        }
        return valid;
    }

    protected void checkComponentStateActive(ScMsg scMsg) throws RuleNodeException {
        if (state != ComponentLifecycleState.ACTIVE) {
            log.debug("Component is not active. Current state [{}] for processor [{}][{}] tenant [{}]", state, entityId.getEntityType(), entityId, tenantId);
            RuleNodeException ruleNodeException = getInactiveException();
            if (scMsg != null) {
                scMsg.getCallback().onFailure(ruleNodeException);
            }
            throw ruleNodeException;
        }
    }

    abstract protected RuleNodeException getInactiveException();

}
