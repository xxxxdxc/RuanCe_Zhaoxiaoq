// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors.ruleChain;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.DebugModeUtil;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActorCtx;
import com.sconnect.server.actors.ScRuleNodeUpdateException;
import com.sconnect.server.actors.shared.ComponentMsgProcessor;
import com.sconnect.server.common.data.ApiUsageRecordKey;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.plugin.ComponentLifecycleState;
import com.sconnect.server.common.data.rule.RuleNode;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.queue.PartitionChangeMsg;
import com.sconnect.server.common.msg.queue.RuleNodeException;
import com.sconnect.server.common.msg.queue.RuleNodeInfo;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.service.component.ComponentDiscoveryService;

/**
 * @author Andrew Shvayka
 */
@Slf4j
public class RuleNodeActorMessageProcessor extends ComponentMsgProcessor<RuleNodeId> {

    private static final String UNKNOWN_NAME = "Unknown";
    private final String ruleChainName;
    private final ScApiUsageReportClient apiUsageClient;
    private final DefaultScContext defaultCtx;
    private final ComponentDiscoveryService componentService;
    private ScNode scNode;
    private RuleNodeInfo info;

    RuleNodeActorMessageProcessor(TenantId tenantId, String ruleChainName,
                                  RuleNodeId ruleNodeId, ActorSystemContext systemContext, ScActorCtx selfActor) {
        this(tenantId, ruleChainName, ruleNodeId, systemContext, selfActor, null);
    }

    RuleNodeActorMessageProcessor(TenantId tenantId, String ruleChainName,
                                  RuleNodeId ruleNodeId, ActorSystemContext systemContext, ScActorCtx selfActor, RuleNode preloadedRuleNode) {
        super(systemContext, tenantId, ruleNodeId);
        this.apiUsageClient = systemContext.getApiUsageClient();
        this.ruleChainName = ruleChainName;
        this.componentService = systemContext.getComponentService();
        // The parent rule chain actor has just loaded this node; reuse it instead of another round trip to the database.
        RuleNode ruleNode = preloadedRuleNode != null && ruleNodeId.equals(preloadedRuleNode.getId()) ?
                copyOf(preloadedRuleNode) : systemContext.getRuleChainService().findRuleNodeById(tenantId, entityId);
        this.info = new RuleNodeInfo(ruleNodeId, ruleChainName, getName(ruleNode));
        replaceSecretUsages(ruleNode);
        this.defaultCtx = new DefaultScContext(systemContext, ruleChainName, new RuleNodeCtx(tenantId, selfActor, ruleNode));
    }

    @Override
    public void start(ScActorCtx context) throws Exception {
        if (isMyNodePartition()) {
            log.debug("[{}][{}] Starting", tenantId, entityId);
            scNode = initComponent(defaultCtx.getSelf());
            if (scNode != null) {
                state = ComponentLifecycleState.ACTIVE;
            }
        }
    }

    @Override
    public void onUpdate(ScActorCtx context) throws Exception {
        RuleNode newRuleNode = systemContext.getRuleChainService().findRuleNodeById(tenantId, entityId);
        if (isMyNodePartition(newRuleNode)) {
            this.info = new RuleNodeInfo(entityId, ruleChainName, getName(newRuleNode));
            replaceSecretUsages(newRuleNode);
            boolean restartRequired = state != ComponentLifecycleState.ACTIVE ||
                    !(defaultCtx.getSelf().getType().equals(newRuleNode.getType()) &&
                            defaultCtx.getSelf().getConfiguration().equals(newRuleNode.getConfiguration()));
            defaultCtx.updateSelf(newRuleNode);
            if (restartRequired) {
                if (scNode != null) {
                    scNode.destroy();
                }
                try {
                    start(context);
                } catch (Exception e) {
                    throw new ScRuleNodeUpdateException("Failed to update rule node", e);
                }
            }
        } else if (scNode != null) {
            stop(null);
            scNode = null;
        }
    }

    @Override
    public void stop(ScActorCtx context) {
        log.debug("[{}][{}] Stopping", tenantId, entityId);
        if (scNode != null) {
            scNode.destroy();
            state = ComponentLifecycleState.SUSPENDED;
        }
    }

    @Override
    public void onPartitionChangeMsg(PartitionChangeMsg msg) throws Exception {
        log.debug("[{}][{}] onPartitionChangeMsg: [{}]", tenantId, entityId, msg);
        if (scNode != null) {
            if (!isMyNodePartition()) {
                stop(null);
                scNode = null;
            } else {
                scNode.onPartitionChangeMsg(defaultCtx, msg);
            }
        } else if (isMyNodePartition()) {
            start(null);
        }
    }

    public void onRuleToSelfMsg(RuleNodeToSelfMsg msg) throws Exception {
        checkComponentStateActive(msg.getMsg());
        ScMsg scMsg = msg.getMsg();
        int ruleNodeCount = scMsg.getAndIncrementRuleNodeCounter();
        var tenantProfileConfiguration = getTenantProfileConfiguration();
        int maxRuleNodeExecutionsPerMessage = tenantProfileConfiguration.getMaxRuleNodeExecsPerMessage();
        if (maxRuleNodeExecutionsPerMessage == 0 || ruleNodeCount < maxRuleNodeExecutionsPerMessage) {
            apiUsageClient.report(tenantId, scMsg.getCustomerId(), ApiUsageRecordKey.RE_EXEC_COUNT);
            persistDebugInputIfAllowed(msg.getMsg(), "Self");
            try {
                scNode.onMsg(defaultCtx, msg.getMsg());
            } catch (Exception e) {
                defaultCtx.tellFailure(msg.getMsg(), e);
            }
        } else {
            scMsg.getCallback().onFailure(new RuleNodeException("Message is processed by more than " + maxRuleNodeExecutionsPerMessage + " rule nodes!", ruleChainName, defaultCtx.getSelf()));
        }
    }

    void onRuleChainToRuleNodeMsg(RuleChainToRuleNodeMsg msg) throws Exception {
        if (!isMyNodePartition()) {
            putToNodePartition(msg.getMsg());
        } else {
            msg.getMsg().getCallback().onProcessingStart(info);
            checkComponentStateActive(msg.getMsg());
            ScMsg scMsg = msg.getMsg();
            int ruleNodeCount = scMsg.getAndIncrementRuleNodeCounter();
            var tenantProfileConfiguration = getTenantProfileConfiguration();
            int maxRuleNodeExecutionsPerMessage = tenantProfileConfiguration.getMaxRuleNodeExecsPerMessage();
            if (maxRuleNodeExecutionsPerMessage == 0 || ruleNodeCount < maxRuleNodeExecutionsPerMessage) {
                apiUsageClient.report(tenantId, scMsg.getCustomerId(), ApiUsageRecordKey.RE_EXEC_COUNT);
                persistDebugInputIfAllowed(msg.getMsg(), msg.getFromRelationType());
                try {
                    scNode.onMsg(msg.getCtx(), msg.getMsg());
                } catch (Exception e) {
                    msg.getCtx().tellFailure(msg.getMsg(), e);
                }
            } else {
                scMsg.getCallback().onFailure(new RuleNodeException("Message is processed by more than " + maxRuleNodeExecutionsPerMessage + " rule nodes!", ruleChainName, defaultCtx.getSelf()));
            }
        }
    }

    @Override
    public String getComponentName() {
        return getName(defaultCtx.getSelf());
    }

    private String getName(RuleNode ruleNode) {
        return ruleNode != null ? ruleNode.getName() : UNKNOWN_NAME;
    }

    private ScNode initComponent(RuleNode ruleNode) throws Exception {
        ScNode scNode = null;
        if (ruleNode != null) {
            Class<?> componentClazz = Class.forName(ruleNode.getType());
            scNode = (ScNode) (componentClazz.getDeclaredConstructor().newInstance());
            scNode.init(defaultCtx, new ScNodeConfiguration(ruleNode.getConfiguration()));
        }
        return scNode;
    }

    @Override
    protected RuleNodeException getInactiveException() {
        return new RuleNodeException("Rule Node is not active! Failed to initialize.", ruleChainName, defaultCtx.getSelf());
    }

    private boolean isMyNodePartition() {
        return isMyNodePartition(defaultCtx.getSelf());
    }

    private boolean isMyNodePartition(RuleNode ruleNode) {
        boolean result = ruleNode == null || !ruleNode.isSingletonMode()
                || systemContext.getDiscoveryService().isMonolith()
                || defaultCtx.isLocalEntity(ruleNode.getId());
        if (!result) {
            log.trace("[{}][{}] Is not my node partition", tenantId, entityId);
        }
        return result;
    }

    //Message will return after processing. See RuleChainActorMessageProcessor.pushToTarget.
    private void putToNodePartition(ScMsg source) {
        ScMsg scMsg = ScMsg.newMsg(source, source.getQueueName(), source.getRuleChainId(), entityId);
        TopicPartitionInfo tpi = systemContext.resolve(ServiceType.SC_RULE_ENGINE, scMsg.getQueueName(), tenantId, defaultCtx.getSelf().getId());
        TransportProtos.ToRuleEngineMsg toQueueMsg = TransportProtos.ToRuleEngineMsg.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setScMsgProto(ScMsg.toProto(scMsg))
                .build();
        systemContext.getClusterService().pushMsgToRuleEngine(tpi, scMsg.getId(), toQueueMsg, null);
        defaultCtx.ack(source);
    }

    private void persistDebugInputIfAllowed(ScMsg msg, String fromNodeConnectionType) {
        if (DebugModeUtil.isDebugAllAvailable(defaultCtx.getSelf())) {
            systemContext.persistDebugInput(tenantId, entityId, msg, fromNodeConnectionType);
        }
    }

    // Secret substitution modifies the configuration JSON in place, and the RuleNode copy constructor shares it,
    // so the configuration is deep-copied to keep the parent rule chain's instance untouched. The copy constructor also
    // skips queueName, configurationVersion and debugMode, which are set explicitly to match a node read from the database.
    @SuppressWarnings("deprecation")
    static RuleNode copyOf(RuleNode ruleNode) {
        RuleNode copy = new RuleNode(ruleNode);
        copy.setQueueName(ruleNode.getQueueName());
        copy.setConfigurationVersion(ruleNode.getConfigurationVersion());
        copy.setDebugMode(ruleNode.isDebugMode());
        if (ruleNode.getConfiguration() != null) {
            copy.setConfiguration(ruleNode.getConfiguration().deepCopy());
        }
        return copy;
    }

    private void replaceSecretUsages(RuleNode ruleNode) {
        if (componentService.getRuleNodeInfo(ruleNode.getType()).map(info -> info.getAnnotation().hasSecrets()).orElse(false)) {
            systemContext.getSecretConfigurationService().replaceSecretUsages(tenantId, ruleNode.getConfiguration());
        }
    }

}
