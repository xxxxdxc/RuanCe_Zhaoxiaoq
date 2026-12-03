// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors.ruleChain;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActor;
import com.sconnect.server.actors.ScActorCtx;
import com.sconnect.server.actors.ScActorId;
import com.sconnect.server.actors.ScEntityActorId;
import com.sconnect.server.actors.service.ContextBasedCreator;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.rule.RuleNode;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.queue.PartitionChangeMsg;

@Slf4j
public class RuleNodeActor extends RuleEngineComponentActor<RuleNodeId, RuleNodeActorMessageProcessor> {

    private final String ruleChainName;
    private final RuleChainId ruleChainId;
    private final RuleNodeId ruleNodeId;
    // Rule node already loaded by the parent rule chain actor; null means the processor reads it from the database
    private RuleNode preloadedRuleNode;

    private RuleNodeActor(ActorSystemContext systemContext, TenantId tenantId,
                          RuleChainId ruleChainId, String ruleChainName, RuleNodeId ruleNodeId, RuleNode preloadedRuleNode) {
        super(systemContext, tenantId, ruleNodeId);
        this.ruleChainName = ruleChainName;
        this.ruleChainId = ruleChainId;
        this.ruleNodeId = ruleNodeId;
        this.preloadedRuleNode = preloadedRuleNode;
    }

    @Override
    protected RuleNodeActorMessageProcessor createProcessor(ScActorCtx ctx) {
        RuleNode ruleNode = preloadedRuleNode;
        // Use the preloaded node for the first init only: init retries and re-inits after a failed start
        // must read the current rule node, which the user may have fixed in the meantime
        preloadedRuleNode = null;
        return new RuleNodeActorMessageProcessor(tenantId, this.ruleChainName, ruleNodeId, systemContext, ctx, ruleNode);
    }

    @Override
    protected boolean doProcess(ScActorMsg msg) {
        switch (msg.getMsgType()) {
            case COMPONENT_LIFE_CYCLE_MSG:
            case RULE_NODE_UPDATED_MSG:
                onComponentLifecycleMsg((ComponentLifecycleMsg) msg);
                break;
            case RULE_CHAIN_TO_RULE_MSG:
                onRuleChainToRuleNodeMsg((RuleChainToRuleNodeMsg) msg);
                break;
            case RULE_TO_SELF_MSG:
                onRuleNodeToSelfMsg((RuleNodeToSelfMsg) msg);
                break;
            case STATS_PERSIST_TICK_MSG:
                onStatsPersistTick(id);
                break;
            case PARTITION_CHANGE_MSG:
                onClusterEventMsg((PartitionChangeMsg) msg);
                break;
            default:
                return false;
        }
        return true;
    }

    private void onRuleNodeToSelfMsg(RuleNodeToSelfMsg msg) {
        if (log.isDebugEnabled()) {
            log.debug("[{}][{}][{}] Going to process rule msg: {}", ruleChainId, id, processor.getComponentName(), msg.getMsg());
        }
        try {
            processor.onRuleToSelfMsg(msg);
            increaseMessagesProcessedCount();
        } catch (Exception e) {
            logAndPersist("onRuleMsg", e);
        }
    }

    private void onRuleChainToRuleNodeMsg(RuleChainToRuleNodeMsg envelope) {
        ScMsg msg = envelope.getMsg();
        if (!msg.isValid()) {
            if (log.isTraceEnabled()) {
                log.trace("Skip processing of message: {} because it is no longer valid!", msg);
            }
            return;
        }
        if (log.isDebugEnabled()) {
            log.debug("[{}][{}][{}] Going to process rule engine msg: {}", ruleChainId, id, processor.getComponentName(), msg);
        }
        try {
            processor.onRuleChainToRuleNodeMsg(envelope);
            increaseMessagesProcessedCount();
        } catch (Exception e) {
            logAndPersist("onRuleMsg", e);
        }
    }

    public static class ActorCreator extends ContextBasedCreator {

        private final TenantId tenantId;
        private final RuleChainId ruleChainId;
        private final String ruleChainName;
        private final RuleNodeId ruleNodeId;
        private final RuleNode ruleNode;

        public ActorCreator(ActorSystemContext context, TenantId tenantId, RuleChainId ruleChainId, String ruleChainName, RuleNodeId ruleNodeId) {
            this(context, tenantId, ruleChainId, ruleChainName, ruleNodeId, null);
        }

        public ActorCreator(ActorSystemContext context, TenantId tenantId, RuleChainId ruleChainId, String ruleChainName, RuleNodeId ruleNodeId, RuleNode ruleNode) {
            super(context);
            this.tenantId = tenantId;
            this.ruleChainId = ruleChainId;
            this.ruleChainName = ruleChainName;
            this.ruleNodeId = ruleNodeId;
            this.ruleNode = ruleNode;
        }

        @Override
        public ScActorId createActorId() {
            return new ScEntityActorId(ruleNodeId);
        }

        @Override
        public ScActor createActor() {
            return new RuleNodeActor(context, tenantId, ruleChainId, ruleChainName, ruleNodeId, ruleNode);
        }
    }

    @Override
    protected RuleChainId getRuleChainId() {
        return ruleChainId;
    }

    @Override
    protected String getRuleChainName() {
        return ruleChainName;
    }

    @Override
    protected long getErrorPersistFrequency() {
        return systemContext.getRuleNodeErrorPersistFrequency();
    }

}
