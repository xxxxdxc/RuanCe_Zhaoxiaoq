// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.shared;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActor;
import com.sconnect.server.actors.ScActorId;
import com.sconnect.server.actors.ScEntityActorId;
import com.sconnect.server.actors.service.ContextAwareActor;
import com.sconnect.server.actors.service.ContextBasedCreator;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.aware.RuleChainAwareMsg;
import com.sconnect.server.common.msg.queue.RuleEngineException;

@Slf4j
public class RuleChainErrorActor extends ContextAwareActor {

    private final TenantId tenantId;
    private final RuleEngineException error;

    private RuleChainErrorActor(ActorSystemContext systemContext, TenantId tenantId, RuleEngineException error) {
        super(systemContext);
        this.tenantId = tenantId;
        this.error = error;
    }

    @Override
    protected boolean doProcess(ScActorMsg msg) {
        if (msg instanceof RuleChainAwareMsg rcMsg) {
            log.debug("[{}] Reply with {} for message {}", tenantId, error.getMessage(), msg);
            rcMsg.getMsg().getCallback().onFailure(error);
            return true;
        } else {
            return false;
        }
    }

    public static class ActorCreator extends ContextBasedCreator {

        private final TenantId tenantId;
        private final RuleChainId ruleChainId;
        private final RuleEngineException error;

        public ActorCreator(ActorSystemContext context, TenantId tenantId, RuleChainId ruleChainId, RuleEngineException error) {
            super(context);
            this.tenantId = tenantId;
            this.ruleChainId = ruleChainId;
            this.error = error;
        }

        @Override
        public ScActorId createActorId() {
            return new ScEntityActorId(ruleChainId);
        }

        @Override
        public ScActor createActor() {
            return new RuleChainErrorActor(context, tenantId, error);
        }
    }

}
