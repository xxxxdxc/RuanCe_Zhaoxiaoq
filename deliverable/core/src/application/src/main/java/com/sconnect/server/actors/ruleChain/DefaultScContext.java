// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors.ruleChain;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.FutureCallback;
import io.netty.channel.EventLoopGroup;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.util.Arrays;
import com.sconnect.common.util.DebugModeUtil;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.ListeningExecutor;
import com.sconnect.rule.engine.api.DashboardReportService;
import com.sconnect.rule.engine.api.DeviceStateManager;
import com.sconnect.rule.engine.api.JobManager;
import com.sconnect.rule.engine.api.MailService;
import com.sconnect.rule.engine.api.MqttClientSettings;
import com.sconnect.rule.engine.api.ScHttpClientSettings;
import com.sconnect.rule.engine.api.NotificationCenter;
import com.sconnect.rule.engine.api.RuleEngineAiChatModelService;
import com.sconnect.rule.engine.api.RuleEngineAlarmService;
import com.sconnect.rule.engine.api.RuleEngineApiUsageStateService;
import com.sconnect.rule.engine.api.RuleEngineAssetProfileCache;
import com.sconnect.rule.engine.api.RuleEngineCalculatedFieldQueueService;
import com.sconnect.rule.engine.api.RuleEngineDeviceProfileCache;
import com.sconnect.rule.engine.api.RuleEngineRpcService;
import com.sconnect.rule.engine.api.RuleEngineTelemetryService;
import com.sconnect.rule.engine.api.ScriptEngine;
import com.sconnect.rule.engine.api.SmsService;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.ScPeContext;
import com.sconnect.rule.engine.api.notification.SlackService;
import com.sconnect.rule.engine.api.sms.SmsSenderFactory;
import com.sconnect.rule.engine.util.TenantIdLoader;
import com.sconnect.script.api.ScriptType;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.HasRuleEngineProfile;
import com.sconnect.server.common.data.HasTenantId;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.rpc.RpcError;
import com.sconnect.server.common.data.rule.RuleNode;
import com.sconnect.server.common.data.rule.RuleNodeState;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.msg.ScMsgProcessingStackItem;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.msg.rpc.FromDeviceRpcResponse;
import com.sconnect.server.dao.ai.AiModelService;
import com.sconnect.server.dao.alarm.AlarmCommentService;
import com.sconnect.server.dao.asset.AssetProfileService;
import com.sconnect.server.dao.asset.AssetService;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.audit.AuditLogService;
import com.sconnect.server.dao.blob.BlobEntityService;
import com.sconnect.server.dao.cassandra.CassandraCluster;
import com.sconnect.server.dao.cf.CalculatedFieldService;
import com.sconnect.server.dao.converter.ConverterService;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.dashboard.DashboardService;
import com.sconnect.server.dao.device.DeviceCredentialsService;
import com.sconnect.server.dao.device.DeviceProfileService;
import com.sconnect.server.dao.device.DeviceService;
import com.sconnect.server.dao.domain.DomainService;
import com.sconnect.server.dao.edge.EdgeEventService;
import com.sconnect.server.dao.edge.EdgeService;
import com.sconnect.server.dao.entity.EntityService;
import com.sconnect.server.dao.entityview.EntityViewService;
import com.sconnect.server.dao.event.EventService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.grouppermission.GroupPermissionService;
import com.sconnect.server.dao.integration.IntegrationService;
import com.sconnect.server.dao.job.JobService;
import com.sconnect.server.dao.mobile.MobileAppBundleService;
import com.sconnect.server.dao.mobile.MobileAppService;
import com.sconnect.server.dao.nosql.CassandraStatementTask;
import com.sconnect.server.dao.nosql.ScResultSetFuture;
import com.sconnect.server.dao.notification.NotificationRequestService;
import com.sconnect.server.dao.notification.NotificationRuleService;
import com.sconnect.server.dao.notification.NotificationTargetService;
import com.sconnect.server.dao.notification.NotificationTemplateService;
import com.sconnect.server.dao.oauth2.OAuth2ClientService;
import com.sconnect.server.dao.ota.DeviceGroupOtaPackageService;
import com.sconnect.server.dao.agent.AgentAppEventService;
import com.sconnect.server.dao.agent.AgentAppProfileService;
import com.sconnect.server.dao.agent.AgentAppUnitService;
import com.sconnect.server.dao.agent.AgentApplicationService;
import com.sconnect.server.dao.agent.AgentBulkActionService;
import com.sconnect.server.dao.agent.AgentProfileService;
import com.sconnect.server.dao.agent.AgentService;
import com.sconnect.server.dao.ota.OtaPackageService;
import com.sconnect.server.dao.ota.OtaPackageStateService;
import com.sconnect.server.dao.pat.ApiKeyService;
import com.sconnect.server.dao.queue.QueueService;
import com.sconnect.server.dao.queue.QueueStatsService;
import com.sconnect.server.dao.relation.RelationService;
import com.sconnect.server.dao.report.ReportService;
import com.sconnect.server.dao.report.ReportTemplateService;
import com.sconnect.server.dao.resource.ResourceService;
import com.sconnect.server.dao.resource.ScResourceDataCache;
import com.sconnect.server.dao.role.RoleService;
import com.sconnect.server.dao.rule.RuleChainService;
import com.sconnect.server.dao.scheduler.SchedulerEventService;
import com.sconnect.server.dao.secret.SecretService;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.dao.timeseries.TimeseriesService;
import com.sconnect.server.dao.user.UserService;
import com.sconnect.server.dao.widget.WidgetTypeService;
import com.sconnect.server.dao.widget.WidgetsBundleService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.IntegrationDownlinkMsgProto;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.common.SimpleScQueueCallback;
import com.sconnect.server.service.executors.PubSubRuleNodeExecutorProvider;
import com.sconnect.server.service.script.RuleNodeJsScriptEngine;
import com.sconnect.server.service.script.RuleNodeScExpressionScriptEngine;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.sconnect.server.common.data.msg.ScMsgType.ATTRIBUTES_DELETED;
import static com.sconnect.server.common.data.msg.ScMsgType.ATTRIBUTES_UPDATED;
import static com.sconnect.server.common.data.msg.ScMsgType.ENTITY_CREATED;

/**
 * Created by ashvayka on 19.03.18.
 */
@Slf4j
public class DefaultScContext implements ScContext, ScPeContext {

    private final ActorSystemContext mainCtx;
    private final String ruleChainName;
    private final RuleNodeCtx nodeCtx;

    public DefaultScContext(ActorSystemContext mainCtx, String ruleChainName, RuleNodeCtx nodeCtx) {
        this.mainCtx = mainCtx;
        this.ruleChainName = ruleChainName;
        this.nodeCtx = nodeCtx;
    }

    @Override
    public void tellSuccess(ScMsg msg) {
        tellNext(msg, Collections.singleton(ScNodeConnectionType.SUCCESS));
    }

    @Override
    public void tellNext(ScMsg msg, String relationType) {
        tellNext(msg, Collections.singleton(relationType));
    }

    @Override
    public void tellNext(ScMsg msg, Set<String> relationTypes) {
        RuleNode ruleNode = nodeCtx.getSelf();
        persistDebugOutput(msg, relationTypes);
        msg.getCallback().onProcessingEnd(ruleNode.getId());
        nodeCtx.getChainActor().tell(new RuleNodeToRuleChainTellNextMsg(ruleNode.getRuleChainId(), ruleNode.getId(), relationTypes, msg, null));
    }

    @Override
    public void tellSelf(ScMsg msg, long delayMs) {
        //TODO: add persistence layer
        mainCtx.scheduleMsgWithDelay(nodeCtx.getSelfActor(), new RuleNodeToSelfMsg(this, msg), delayMs);
    }

    @Override
    public void input(ScMsg msg, RuleChainId ruleChainId) {
        if (!msg.isValid()) {
            return;
        }
        RuleChainId selfRuleChainId = nodeCtx.getSelf().getRuleChainId();
        RuleNodeId selfId = nodeCtx.getSelf().getId();
        if (msg.isAlreadyInStack(selfRuleChainId, selfId)) {
            log.warn("[{}] Detected rule chain processing loop for rule node [{}] in rule chain [{}]. " +
                     "The message will be failed to prevent infinite loop. " +
                     "Please check the rule chain configuration for circular references.",
                    nodeCtx.getTenantId(), selfId, selfRuleChainId);
            tellFailure(msg, new RuntimeException(
                    "Detected rule chain processing loop for rule node [" + selfId + "] " +
                    "in rule chain [" + selfRuleChainId + "]. " +
                    "Please check the rule chain configuration for circular references."));
            return;
        }
        ScMsg scMsg = msg.copy()
                .ruleChainId(ruleChainId)
                .resetRuleNodeId()
                .build();
        scMsg.pushToStack(selfRuleChainId, selfId);
        TopicPartitionInfo tpi = resolvePartition(msg);
        doEnqueue(tpi, scMsg, new SimpleScQueueCallback(md -> ack(msg), t -> tellFailure(msg, t)));
    }

    @Override
    public void output(ScMsg msg, String relationType) {
        ScMsgProcessingStackItem item = msg.popFormStack();
        if (item == null) {
            ack(msg);
        } else {
            persistDebugOutput(msg, relationType);
            nodeCtx.getChainActor().tell(new RuleChainOutputMsg(item.getRuleChainId(), item.getRuleNodeId(), relationType, msg));
        }
    }

    @Override
    public void enqueue(ScMsg scMsg, Runnable onSuccess, Consumer<Throwable> onFailure) {
        enqueue(scMsg, scMsg.getQueueName(), onSuccess, onFailure);
    }

    @Override
    public void enqueue(ScMsg scMsg, String queueName, Runnable onSuccess, Consumer<Throwable> onFailure) {
        TopicPartitionInfo tpi = resolvePartition(scMsg, queueName);
        enqueue(tpi, scMsg, onFailure, onSuccess);
    }

    private void enqueue(TopicPartitionInfo tpi, ScMsg scMsg, Consumer<Throwable> onFailure, Runnable onSuccess) {
        if (!scMsg.isValid()) {
            log.trace("[{}] Skip invalid message: {}", getTenantId(), scMsg);
            if (onFailure != null) {
                onFailure.accept(new IllegalArgumentException("Source message is no longer valid!"));
            }
            return;
        }
        doEnqueue(tpi, scMsg, new SimpleScQueueCallback(
                metadata -> {
                    persistDebugOutput(scMsg, ScNodeConnectionType.TO_ROOT_RULE_CHAIN);
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                },
                t -> {
                    if (onFailure != null) {
                        onFailure.accept(t);
                    } else {
                        log.debug("[{}] Failed to put item into queue!", nodeCtx.getTenantId().getId(), t);
                    }
                }));
    }

    private void doEnqueue(TopicPartitionInfo tpi, ScMsg scMsg, ScQueueCallback callback) {
        TransportProtos.ToRuleEngineMsg msg = TransportProtos.ToRuleEngineMsg.newBuilder()
                .setTenantIdMSB(getTenantId().getId().getMostSignificantBits())
                .setTenantIdLSB(getTenantId().getId().getLeastSignificantBits())
                .setScMsgProto(ScMsg.toProto(scMsg))
                .build();
        mainCtx.getClusterService().pushMsgToRuleEngine(tpi, scMsg.getId(), msg, callback);
    }

    @Override
    public void enqueueForTellFailure(ScMsg scMsg, String failureMessage) {
        TopicPartitionInfo tpi = resolvePartition(scMsg);
        enqueueForTellNext(tpi, scMsg, Collections.singleton(ScNodeConnectionType.FAILURE), failureMessage, null, null);
    }

    @Override
    public void enqueueForTellFailure(ScMsg scMsg, Throwable th) {
        TopicPartitionInfo tpi = resolvePartition(scMsg);
        enqueueForTellNext(tpi, scMsg, Collections.singleton(ScNodeConnectionType.FAILURE), getFailureMessage(th), null, null);
    }

    @Override
    public void enqueueForTellNext(ScMsg scMsg, String relationType) {
        TopicPartitionInfo tpi = resolvePartition(scMsg);
        enqueueForTellNext(tpi, scMsg, Collections.singleton(relationType), null, null, null);
    }

    @Override
    public void enqueueForTellNext(ScMsg scMsg, Set<String> relationTypes) {
        TopicPartitionInfo tpi = resolvePartition(scMsg);
        enqueueForTellNext(tpi, scMsg, relationTypes, null, null, null);
    }

    @Override
    public void enqueueForTellNext(ScMsg scMsg, String relationType, Runnable onSuccess, Consumer<Throwable> onFailure) {
        TopicPartitionInfo tpi = resolvePartition(scMsg);
        enqueueForTellNext(tpi, scMsg, Collections.singleton(relationType), null, onSuccess, onFailure);
    }

    @Override
    public void enqueueForTellNext(ScMsg scMsg, Set<String> relationTypes, Runnable onSuccess, Consumer<Throwable> onFailure) {
        TopicPartitionInfo tpi = resolvePartition(scMsg);
        enqueueForTellNext(tpi, scMsg, relationTypes, null, onSuccess, onFailure);
    }

    @Override
    public void enqueueForTellNext(ScMsg scMsg, String queueName, String relationType, Runnable onSuccess, Consumer<Throwable> onFailure) {
        TopicPartitionInfo tpi = resolvePartition(scMsg, queueName);
        enqueueForTellNext(tpi, queueName, scMsg, Collections.singleton(relationType), null, onSuccess, onFailure);
    }

    @Override
    public void enqueueForTellNext(ScMsg scMsg, String queueName, Set<String> relationTypes, Runnable onSuccess, Consumer<Throwable> onFailure) {
        TopicPartitionInfo tpi = resolvePartition(scMsg, queueName);
        enqueueForTellNext(tpi, queueName, scMsg, relationTypes, null, onSuccess, onFailure);
    }

    private TopicPartitionInfo resolvePartition(ScMsg scMsg, String queueName) {
        return mainCtx.resolve(ServiceType.SC_RULE_ENGINE, queueName, getTenantId(), scMsg.getOriginator());
    }

    private TopicPartitionInfo resolvePartition(ScMsg scMsg) {
        return resolvePartition(scMsg, scMsg.getQueueName());
    }

    private void enqueueForTellNext(TopicPartitionInfo tpi, ScMsg source, Set<String> relationTypes, String failureMessage, Runnable onSuccess, Consumer<Throwable> onFailure) {
        enqueueForTellNext(tpi, source.getQueueName(), source, relationTypes, failureMessage, onSuccess, onFailure);
    }

    private void enqueueForTellNext(TopicPartitionInfo tpi, String queueName, ScMsg source, Set<String> relationTypes, String failureMessage, Runnable onSuccess, Consumer<Throwable> onFailure) {
        if (!source.isValid()) {
            log.trace("[{}] Skip invalid message: {}", getTenantId(), source);
            if (onFailure != null) {
                onFailure.accept(new IllegalArgumentException("Source message is no longer valid!"));
            }
            return;
        }
        RuleNode ruleNode = nodeCtx.getSelf();
        RuleChainId ruleChainId = ruleNode.getRuleChainId();
        RuleNodeId ruleNodeId = ruleNode.getId();
        ScMsg scMsg = ScMsg.newMsg(source, queueName, ruleChainId, ruleNodeId);
        TransportProtos.ToRuleEngineMsg.Builder msg = TransportProtos.ToRuleEngineMsg.newBuilder()
                .setTenantIdMSB(getTenantId().getId().getMostSignificantBits())
                .setTenantIdLSB(getTenantId().getId().getLeastSignificantBits())
                .setScMsgProto(ScMsg.toProto(scMsg))
                .addAllRelationTypes(relationTypes);
        if (failureMessage != null) {
            msg.setFailureMessage(failureMessage);
        }
        mainCtx.getClusterService().pushMsgToRuleEngine(tpi, scMsg.getId(), msg.build(), new SimpleScQueueCallback(
                metadata -> {
                    persistDebugOutput(scMsg, relationTypes, null, failureMessage);
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                },
                t -> {
                    if (onFailure != null) {
                        onFailure.accept(t);
                    } else {
                        log.debug("[{}] Failed to put item into queue!", nodeCtx.getTenantId().getId(), t);
                    }
                }));
    }

    @Override
    public void ack(ScMsg scMsg) {
        RuleNode ruleNode = nodeCtx.getSelf();
        persistDebugOutput(scMsg, ScNodeConnectionType.ACK);
        scMsg.getCallback().onProcessingEnd(ruleNode.getId());
        scMsg.getCallback().onSuccess();
    }

    @Override
    public boolean isLocalEntity(EntityId entityId) {
        return mainCtx.resolve(ServiceType.SC_RULE_ENGINE, getQueueName(), getTenantId(), entityId).isMyPartition();
    }

    @Override
    public void tellFailure(ScMsg msg, Throwable th) {
        RuleNode ruleNode = nodeCtx.getSelf();
        persistDebugOutput(msg, Set.of(ScNodeConnectionType.FAILURE), th, null);
        String failureMessage = getFailureMessage(th);
        nodeCtx.getChainActor().tell(new RuleNodeToRuleChainTellNextMsg(ruleNode.getRuleChainId(),
                ruleNode.getId(), Collections.singleton(ScNodeConnectionType.FAILURE),
                msg, failureMessage));
    }

    public void updateSelf(RuleNode self) {
        nodeCtx.setSelf(self);
    }

    @Override
    public ScMsg newMsg(String queueName, String type, EntityId originator, CustomerId customerId, ScMsgMetaData metaData, String data) {
        return ScMsg.newMsg()
                .queueName(queueName)
                .type(type)
                .originator(originator)
                .customerId(customerId)
                .copyMetaData(metaData)
                .data(data)
                .ruleChainId(nodeCtx.getSelf().getRuleChainId())
                .ruleNodeId(nodeCtx.getSelf().getId())
                .build();
    }

    @Override
    public ScMsg transformMsg(ScMsg origMsg, String type, EntityId originator, ScMsgMetaData metaData, String data) {
        return origMsg.transform()
                .type(type)
                .originator(originator)
                .metaData(metaData)
                .data(data)
                .build();
    }

    @Override
    public ScMsg newMsg(String queueName, ScMsgType type, EntityId originator, ScMsgMetaData metaData, String data) {
        return newMsg(queueName, type, originator, null, metaData, data);
    }

    @Override
    public ScMsg newMsg(String queueName, ScMsgType type, EntityId originator, CustomerId customerId, ScMsgMetaData metaData, String data) {
        return ScMsg.newMsg()
                .queueName(queueName)
                .type(type)
                .originator(originator)
                .customerId(customerId)
                .copyMetaData(metaData)
                .data(data)
                .ruleChainId(nodeCtx.getSelf().getRuleChainId())
                .ruleNodeId(nodeCtx.getSelf().getId())
                .build();
    }

    @Override
    public ScMsg transformMsg(ScMsg origMsg, ScMsgType type, EntityId originator, ScMsgMetaData metaData, String data) {
        return origMsg.transform()
                .type(type)
                .originator(originator)
                .metaData(metaData)
                .data(data)
                .build();
    }

    @Override
    public ScMsg transformMsg(ScMsg origMsg, ScMsgMetaData metaData, String data) {
        return origMsg.transform()
                .metaData(metaData)
                .data(data)
                .build();
    }

    @Override
    public ScMsg transformMsgOriginator(ScMsg origMsg, EntityId originator) {
        return origMsg.transform()
                .originator(originator)
                .build();
    }

    @Override
    public ScMsg customerCreatedMsg(Customer customer, RuleNodeId ruleNodeId) {
        return entityActionMsg(customer, customer.getId(), ruleNodeId, ENTITY_CREATED);
    }

    @Override
    public ScMsg deviceCreatedMsg(Device device, RuleNodeId ruleNodeId) {
        DeviceProfile deviceProfile = null;
        if (device.getDeviceProfileId() != null) {
            deviceProfile = mainCtx.getDeviceProfileCache().find(device.getDeviceProfileId());
        }
        return entityActionMsg(device, device.getId(), ruleNodeId, ENTITY_CREATED, deviceProfile);
    }

    @Override
    public ScMsg assetCreatedMsg(Asset asset, RuleNodeId ruleNodeId) {
        AssetProfile assetProfile = null;
        if (asset.getAssetProfileId() != null) {
            assetProfile = mainCtx.getAssetProfileCache().find(asset.getAssetProfileId());
        }
        return entityActionMsg(asset, asset.getId(), ruleNodeId, ENTITY_CREATED, assetProfile);
    }

    @Override
    public ScMsg alarmActionMsg(Alarm alarm, RuleNodeId ruleNodeId, String action) {
        EntityId originator = alarm.getOriginator();
        HasRuleEngineProfile profile = getRuleEngineProfile(originator);
        return entityActionMsg(alarm, originator, ruleNodeId, action, profile);
    }

    @Override
    public ScMsg alarmActionMsg(Alarm alarm, RuleNodeId ruleNodeId, ScMsgType actionMsgType) {
        EntityId originator = alarm.getOriginator();
        HasRuleEngineProfile profile = getRuleEngineProfile(originator);
        return entityActionMsg(alarm, originator, ruleNodeId, actionMsgType, profile);
    }

    private HasRuleEngineProfile getRuleEngineProfile(EntityId originator) {
        HasRuleEngineProfile profile = null;
        if (EntityType.DEVICE.equals(originator.getEntityType())) {
            DeviceId deviceId = new DeviceId(originator.getId());
            profile = mainCtx.getDeviceProfileCache().get(getTenantId(), deviceId);
        } else if (EntityType.ASSET.equals(originator.getEntityType())) {
            AssetId assetId = new AssetId(originator.getId());
            profile = mainCtx.getAssetProfileCache().get(getTenantId(), assetId);
        }
        return profile;
    }

    @Override
    public ScMsg attributesUpdatedActionMsg(EntityId originator, RuleNodeId ruleNodeId, String scope, List<AttributeKvEntry> attributes) {
        ObjectNode entityNode = JacksonUtil.newObjectNode();
        if (attributes != null) {
            attributes.forEach(attributeKvEntry -> JacksonUtil.addKvEntry(entityNode, attributeKvEntry));
        }
        return attributesActionMsg(originator, ruleNodeId, scope, ATTRIBUTES_UPDATED, JacksonUtil.toString(entityNode));
    }

    @Override
    public ScMsg attributesDeletedActionMsg(EntityId originator, RuleNodeId ruleNodeId, String scope, List<String> keys) {
        ObjectNode entityNode = JacksonUtil.newObjectNode();
        ArrayNode attrsArrayNode = entityNode.putArray("attributes");
        if (keys != null) {
            keys.forEach(attrsArrayNode::add);
        }
        return attributesActionMsg(originator, ruleNodeId, scope, ATTRIBUTES_DELETED, JacksonUtil.toString(entityNode));
    }

    private ScMsg attributesActionMsg(EntityId originator, RuleNodeId ruleNodeId, String scope, ScMsgType actionMsgType, String msgData) {
        ScMsgMetaData scMsgMetaData = getActionMetaData(ruleNodeId);
        scMsgMetaData.putValue("scope", scope);
        HasRuleEngineProfile profile = getRuleEngineProfile(originator);
        return entityActionMsg(originator, scMsgMetaData, msgData, actionMsgType, profile);
    }

    public <E, I extends EntityId> ScMsg entityActionMsg(E entity, I id, RuleNodeId ruleNodeId, ScMsgType actionMsgType) {
        return entityActionMsg(entity, id, ruleNodeId, actionMsgType, null);
    }

    @Deprecated(since = "3.6.0", forRemoval = true)
    public <E, I extends EntityId, K extends HasRuleEngineProfile> ScMsg entityActionMsg(E entity, I id, RuleNodeId ruleNodeId, String action, K profile) {
        try {
            return entityActionMsg(id, getActionMetaData(ruleNodeId), JacksonUtil.toString(JacksonUtil.valueToTree(entity)), action, profile);
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Failed to process " + id.getEntityType().name().toLowerCase() + " " + action + " msg: " + e);
        }
    }

    @Deprecated(since = "3.6.0", forRemoval = true)
    private <I extends EntityId, K extends HasRuleEngineProfile> ScMsg entityActionMsg(I id, ScMsgMetaData msgMetaData, String msgData, String action, K profile) {
        String defaultQueueName = null;
        RuleChainId defaultRuleChainId = null;
        if (profile != null) {
            defaultQueueName = profile.getDefaultQueueName();
            defaultRuleChainId = profile.getDefaultRuleChainId();
        }
        return ScMsg.newMsg()
                .queueName(defaultQueueName)
                .type(action)
                .originator(id)
                .copyMetaData(msgMetaData)
                .data(msgData)
                .ruleChainId(defaultRuleChainId)
                .build();
    }

    public <E, I extends EntityId, K extends HasRuleEngineProfile> ScMsg entityActionMsg(E entity, I id, RuleNodeId ruleNodeId, ScMsgType actionMsgType, K profile) {
        try {
            return entityActionMsg(id, getActionMetaData(ruleNodeId), JacksonUtil.toString(JacksonUtil.valueToTree(entity)), actionMsgType, profile);
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Failed to process " + id.getEntityType().name().toLowerCase() + " " + actionMsgType.name() + " msg: " + e);
        }
    }

    private <I extends EntityId, K extends HasRuleEngineProfile> ScMsg entityActionMsg(I id, ScMsgMetaData msgMetaData, String msgData, ScMsgType actionMsgType, K profile) {
        String defaultQueueName = null;
        RuleChainId defaultRuleChainId = null;
        if (profile != null) {
            defaultQueueName = profile.getDefaultQueueName();
            defaultRuleChainId = profile.getDefaultRuleChainId();
        }
        return ScMsg.newMsg()
                .queueName(defaultQueueName)
                .type(actionMsgType)
                .originator(id)
                .copyMetaData(msgMetaData)
                .data(msgData)
                .ruleChainId(defaultRuleChainId)
                .build();
    }

    @Override
    public RuleNodeId getSelfId() {
        return nodeCtx.getSelf().getId();
    }

    @Override
    public RuleNode getSelf() {
        return nodeCtx.getSelf();
    }

    @Override
    public String getRuleChainName() {
        return ruleChainName;
    }

    @Override
    public String getQueueName() {
        return getSelf().getQueueName();
    }

    @Override
    public TenantId getTenantId() {
        return nodeCtx.getTenantId();
    }

    @Override
    public ListeningExecutor getMailExecutor() {
        return mainCtx.getMailExecutor();
    }

    @Override
    public ListeningExecutor getSmsExecutor() {
        return mainCtx.getSmsExecutor();
    }

    @Override
    public ListeningExecutor getDbCallbackExecutor() {
        return mainCtx.getDbCallbackExecutor();
    }

    @Override
    public ListeningExecutor getExternalCallExecutor() {
        return mainCtx.getExternalCallExecutorService();
    }

    @Override
    public ListeningExecutor getNotificationExecutor() {
        return mainCtx.getNotificationExecutor();
    }

    @Override
    public PubSubRuleNodeExecutorProvider getPubSubRuleNodeExecutorProvider() {
        return mainCtx.getPubSubRuleNodeExecutorProvider();
    }

    @Override
    @Deprecated
    public ScriptEngine createJsScriptEngine(String script, String... argNames) {
        return new RuleNodeJsScriptEngine(getTenantId(), mainCtx.getJsInvokeService(), script, argNames);
    }

    private ScriptEngine createJsScriptEngine(String script, ScriptType scriptType, String... argNames) {
        return new RuleNodeJsScriptEngine(getTenantId(), mainCtx.getJsInvokeService(), scriptType, script, argNames);
    }

    private ScriptEngine createScExpressionScriptEngine(String script, ScriptType scriptType, String... argNames) {
        if (mainCtx.getScExpressionInvokeService() == null) {
            throw new RuntimeException("SC_EXPRESSION execution is disabled!");
        }
        return new RuleNodeScExpressionScriptEngine(getTenantId(), mainCtx.getScExpressionInvokeService(), scriptType, script, argNames);
    }

    @Override
    public ScriptEngine createScriptEngine(ScriptLanguage scriptLang, String script, String... argNames) {
        return createScriptEngine(scriptLang, ScriptType.RULE_NODE_SCRIPT, script, argNames);
    }

    @Override
    public ScriptEngine createAttributesScriptEngine(ScriptLanguage scriptLang, String script) {
        return createScriptEngine(scriptLang, ScriptType.ATTRIBUTES_SCRIPT, script, "attributes");
    }

    public ScriptEngine createScriptEngine(ScriptLanguage scriptLang, ScriptType scriptType, String script, String... argNames) {
        if (scriptLang == null) {
            scriptLang = ScriptLanguage.JS;
        }
        if (StringUtils.isBlank(script)) {
            throw new RuntimeException(scriptLang.name() + " script is blank!");
        }
        switch (scriptLang) {
            case JS:
                return createJsScriptEngine(script, scriptType, argNames);
            case SC_EXPRESSION:
                if (Arrays.isNullOrEmpty(argNames)) {
                    return createScExpressionScriptEngine(script, scriptType, "msg", "metadata", "msgType");
                } else {
                    return createScExpressionScriptEngine(script, scriptType, argNames);
                }
            default:
                throw new RuntimeException("Unsupported script language: " + scriptLang.name());
        }
    }

    @Override
    public EventService getEventService() {
        return mainCtx.getEventService();
    }

    @Override
    public String getServiceId() {
        return mainCtx.getServiceInfoProvider().getServiceId();
    }

    @Override
    public AttributesService getAttributesService() {
        return mainCtx.getAttributesService();
    }

    @Override
    public CustomerService getCustomerService() {
        return mainCtx.getCustomerService();
    }

    @Override
    public TenantService getTenantService() {
        return mainCtx.getTenantService();
    }

    @Override
    public UserService getUserService() {
        return mainCtx.getUserService();
    }

    @Override
    public AssetService getAssetService() {
        return mainCtx.getAssetService();
    }

    @Override
    public DeviceService getDeviceService() {
        return mainCtx.getDeviceService();
    }

    @Override
    public DeviceProfileService getDeviceProfileService() {
        return mainCtx.getDeviceProfileService();
    }

    @Override
    public AssetProfileService getAssetProfileService() {
        return mainCtx.getAssetProfileService();
    }

    @Override
    public DeviceCredentialsService getDeviceCredentialsService() {
        return mainCtx.getDeviceCredentialsService();
    }

    @Override
    public DeviceStateManager getDeviceStateManager() {
        return mainCtx.getDeviceStateManager();
    }

    @Override
    public String getDeviceStateNodeRateLimitConfig() {
        return mainCtx.getDeviceStateNodeRateLimitConfig();
    }

    @Override
    public ScClusterService getClusterService() {
        return mainCtx.getClusterService();
    }

    @Override
    public DashboardService getDashboardService() {
        return mainCtx.getDashboardService();
    }

    @Override
    public RuleEngineAlarmService getAlarmService() {
        return mainCtx.getAlarmService();
    }

    @Override
    public AlarmCommentService getAlarmCommentService() {
        return mainCtx.getAlarmCommentService();
    }

    @Override
    public RuleChainService getRuleChainService() {
        return mainCtx.getRuleChainService();
    }

    @Override
    public TimeseriesService getTimeseriesService() {
        return mainCtx.getTsService();
    }

    @Override
    public RuleEngineTelemetryService getTelemetryService() {
        return mainCtx.getTsSubService();
    }

    @Override
    public RelationService getRelationService() {
        return mainCtx.getRelationService();
    }

    @Override
    public EntityViewService getEntityViewService() {
        return mainCtx.getEntityViewService();
    }

    @Override
    public ResourceService getResourceService() {
        return mainCtx.getResourceService();
    }

    @Override
    public ScResourceDataCache getScResourceDataCache() {
        return mainCtx.getResourceDataCache();
    }

    @Override
    public OtaPackageService getOtaPackageService() {
        return mainCtx.getOtaPackageService();
    }

    @Override
    public OtaPackageStateService getOtaPackageStateService() {
        return mainCtx.getOtaPackageStateService();
    }

    @Override
    public RuleEngineDeviceProfileCache getDeviceProfileCache() {
        return mainCtx.getDeviceProfileCache();
    }

    @Override
    public RuleEngineAssetProfileCache getAssetProfileCache() {
        return mainCtx.getAssetProfileCache();
    }

    @Override
    public EdgeService getEdgeService() {
        return mainCtx.getEdgeService();
    }

    @Override
    public EdgeEventService getEdgeEventService() {
        return mainCtx.getEdgeEventService();
    }

    @Override
    public QueueService getQueueService() {
        return mainCtx.getQueueService();
    }

    @Override
    public QueueStatsService getQueueStatsService() {
        return mainCtx.getQueueStatsService();
    }

    @Override
    public EventLoopGroup getSharedEventLoop() {
        return mainCtx.getSharedEventLoopGroupService().getSharedEventLoopGroup();
    }

    @Override
    public MailService getMailService() {
        return mainCtx.getMailService();
    }

    @Override
    public SmsService getSmsService() {
        if (mainCtx.isAllowSystemSmsService()) {
            return mainCtx.getSmsService();
        } else {
            throw new RuntimeException("Access to System SMS Service is forbidden!");
        }
    }

    @Override
    public SmsSenderFactory getSmsSenderFactory() {
        return mainCtx.getSmsSenderFactory();
    }

    @Override
    public NotificationCenter getNotificationCenter() {
        return mainCtx.getNotificationCenter();
    }

    @Override
    public NotificationTargetService getNotificationTargetService() {
        return mainCtx.getNotificationTargetService();
    }

    @Override
    public NotificationTemplateService getNotificationTemplateService() {
        return mainCtx.getNotificationTemplateService();
    }

    @Override
    public NotificationRequestService getNotificationRequestService() {
        return mainCtx.getNotificationRequestService();
    }

    @Override
    public NotificationRuleService getNotificationRuleService() {
        return mainCtx.getNotificationRuleService();
    }

    @Override
    public OAuth2ClientService getOAuth2ClientService() {
        return mainCtx.getOAuth2ClientService();
    }

    @Override
    public DomainService getDomainService() {
        return mainCtx.getDomainService();
    }

    @Override
    public MobileAppService getMobileAppService() {
        return mainCtx.getMobileAppService();
    }

    @Override
    public MobileAppBundleService getMobileAppBundleService() {
        return mainCtx.getMobileAppBundleService();
    }

    @Override
    public SlackService getSlackService() {
        return mainCtx.getSlackService();
    }

    @Override
    public CalculatedFieldService getCalculatedFieldService() {
        return mainCtx.getCalculatedFieldService();
    }

    @Override
    public RuleEngineCalculatedFieldQueueService getCalculatedFieldQueueService() {
        return mainCtx.getCalculatedFieldQueueService();
    }

    @Override
    public JobService getJobService() {
        return mainCtx.getJobService();
    }

    @Override
    public JobManager getJobManager() {
        return mainCtx.getJobManager();
    }

    @Override
    public ApiKeyService getApiKeyService() {
        return mainCtx.getApiKeyService();
    }

    @Override
    public boolean isExternalNodeForceAck() {
        return mainCtx.isExternalNodeForceAck();
    }

    @Override
    public RuleEngineRpcService getRpcService() {
        return mainCtx.getScRuleEngineDeviceRpcService();
    }

    @Override
    public ScPeContext getPeContext() {
        return this;
    }

    @Override
    public IntegrationService getIntegrationService() {
        return mainCtx.getIntegrationService();
    }

    @Override
    public EntityGroupService getEntityGroupService() {
        return mainCtx.getEntityGroupService();
    }

    @Override
    public DashboardReportService getDashboardReportService() {
        return mainCtx.getDashboardReportService();
    }

    @Override
    public BlobEntityService getBlobEntityService() {
        return mainCtx.getBlobEntityService();
    }

    @Override
    public ReportTemplateService getReportTemplateService() {
        return mainCtx.getReportTemplateService();
    }

    @Override
    public ReportService getReportService() {
        return mainCtx.getReportService();
    }

    @Override
    public GroupPermissionService getGroupPermissionService() {
        return mainCtx.getGroupPermissionService();
    }

    @Override
    public RoleService getRoleService() {
        return mainCtx.getRoleService();
    }

    @Override
    public EntityId getOwner(TenantId tenantId, EntityId entityId) {
        return mainCtx.getOwnersCacheService().getOwner(tenantId, entityId);
    }

    @Override
    public void clearOwners(EntityId entityId) {
        mainCtx.getOwnersCacheService().clearOwners(entityId);
    }

    @Override
    public Set<EntityId> getChildOwners(TenantId tenantId, EntityId parentOwnerId) {
        return mainCtx.getOwnersCacheService().getChildOwners(tenantId, parentOwnerId);
    }

    @Override
    public void changeDashboardOwner(TenantId tenantId, EntityId targetOwnerId, Dashboard entity) throws SconnectException {
        mainCtx.getOwnersCacheService().changeDashboardOwner(tenantId, targetOwnerId, entity);
    }

    @Override
    public void changeUserOwner(TenantId tenantId, EntityId targetOwnerId, User entity) throws SconnectException {
        mainCtx.getOwnersCacheService().changeUserOwner(tenantId, targetOwnerId, entity);
    }

    @Override
    public void changeCustomerOwner(TenantId tenantId, EntityId targetOwnerId, Customer entity) throws SconnectException {
        mainCtx.getOwnersCacheService().changeCustomerOwner(tenantId, targetOwnerId, entity);
    }

    @Override
    public void changeEntityViewOwner(TenantId tenantId, EntityId targetOwnerId, EntityView entity) throws SconnectException {
        mainCtx.getOwnersCacheService().changeEntityViewOwner(tenantId, targetOwnerId, entity);
    }

    @Override
    public void changeAssetOwner(TenantId tenantId, EntityId targetOwnerId, Asset entity) throws SconnectException {
        mainCtx.getOwnersCacheService().changeAssetOwner(tenantId, targetOwnerId, entity);
    }

    @Override
    public void changeDeviceOwner(TenantId tenantId, EntityId targetOwnerId, Device entity) throws SconnectException {
        mainCtx.getOwnersCacheService().changeDeviceOwner(tenantId, targetOwnerId, entity);
    }

    @Override
    public void changeEntityOwner(TenantId tenantId, EntityId targetOwnerId, EntityId entityId) throws SconnectException {
        mainCtx.getOwnersCacheService().changeEntityOwner(tenantId, targetOwnerId, entityId);
    }

    @Override
    public void pushToIntegration(IntegrationId integrationId, ScMsg msg, FutureCallback<Void> callback) {
        boolean restApiCall = msg.isTypeOf(ScMsgType.RPC_CALL_FROM_SERVER_TO_DEVICE);
        UUID requestUUID;
        String serviceId;
        if (restApiCall) {
            String tmp = msg.getMetaData().getValue("requestUUID");
            serviceId = msg.getMetaData().getValue("originServiceId");

            if (serviceId == null) {
                throw new RuntimeException("Origin Service Id is not present in the message metadata!");
            }

            requestUUID = !StringUtils.isEmpty(tmp) ? UUID.fromString(tmp) : UUID.randomUUID();
            tmp = msg.getMetaData().getValue("oneway");
            boolean oneway = !StringUtils.isEmpty(tmp) && Boolean.parseBoolean(tmp);
            if (!oneway) {
                throw new RuntimeException("Only oneway RPC calls are supported in the integration!");
            }
        } else {
            requestUUID = null;
            serviceId = null;
        }

        IntegrationDownlinkMsgProto downlinkMsgProto = IntegrationDownlinkMsgProto.newBuilder()
                .setTenantIdMSB(getTenantId().getId().getMostSignificantBits())
                .setTenantIdLSB(getTenantId().getId().getLeastSignificantBits())
                .setIntegrationIdMSB(integrationId.getId().getMostSignificantBits())
                .setIntegrationIdLSB(integrationId.getId().getLeastSignificantBits())
                .setDataProto(ScMsg.toProto(msg))
                .build();
        mainCtx.getDownlinkService().onRuleEngineDownlinkMsg(getTenantId(), integrationId, downlinkMsgProto, new ScCallback() {

            @Override
            public void onSuccess() {
                if (restApiCall) {
                    FromDeviceRpcResponse response = new FromDeviceRpcResponse(requestUUID, null, null);
                    mainCtx.getClusterService().pushNotificationToCore(serviceId, response, null);
                }
                callback.onSuccess(null);
            }

            @Override
            public void onFailure(Throwable t) {
                if (restApiCall) {
                    FromDeviceRpcResponse response = new FromDeviceRpcResponse(requestUUID, null, RpcError.INTERNAL);
                    mainCtx.getClusterService().pushNotificationToCore(serviceId, response, null);
                }
                callback.onFailure(t);
            }
        });
    }

    @Override
    public CassandraCluster getCassandraCluster() {
        return mainCtx.getCassandraCluster();
    }

    @Override
    public ScResultSetFuture submitCassandraReadTask(CassandraStatementTask task) {
        return mainCtx.getCassandraBufferedRateReadExecutor().submit(task);
    }

    @Override
    public ScResultSetFuture submitCassandraWriteTask(CassandraStatementTask task) {
        return mainCtx.getCassandraBufferedRateWriteExecutor().submit(task);
    }

    @Override
    public PageData<RuleNodeState> findRuleNodeStates(PageLink pageLink) {
        if (log.isDebugEnabled()) {
            log.debug("[{}][{}] Fetch Rule Node States.", getTenantId(), getSelfId());
        }
        return mainCtx.getRuleNodeStateService().findByRuleNodeId(getTenantId(), getSelfId(), pageLink);
    }

    @Override
    public RuleNodeState findRuleNodeStateForEntity(EntityId entityId) {
        if (log.isDebugEnabled()) {
            log.debug("[{}][{}][{}] Fetch Rule Node State for entity.", getTenantId(), getSelfId(), entityId);
        }
        return mainCtx.getRuleNodeStateService().findByRuleNodeIdAndEntityId(getTenantId(), getSelfId(), entityId);
    }

    @Override
    public RuleNodeState saveRuleNodeState(RuleNodeState state) {
        if (log.isDebugEnabled()) {
            log.debug("[{}][{}][{}] Persist Rule Node State for entity: {}", getTenantId(), getSelfId(), state.getEntityId(), state.getStateData());
        }
        state.setRuleNodeId(getSelfId());
        return mainCtx.getRuleNodeStateService().save(getTenantId(), state);
    }

    @Override
    public void clearRuleNodeStates() {
        if (log.isDebugEnabled()) {
            log.debug("[{}][{}] Going to clear rule node states", getTenantId(), getSelfId());
        }
        mainCtx.getRuleNodeStateService().removeByRuleNodeId(getTenantId(), getSelfId());
    }

    @Override
    public void removeRuleNodeStateForEntity(EntityId entityId) {
        if (log.isDebugEnabled()) {
            log.debug("[{}][{}][{}] Remove Rule Node State for entity.", getTenantId(), getSelfId(), entityId);
        }
        mainCtx.getRuleNodeStateService().removeByRuleNodeIdAndEntityId(getTenantId(), getSelfId(), entityId);
    }

    @Override
    public void addTenantProfileListener(Consumer<TenantProfile> listener) {
        mainCtx.getTenantProfileCache().addListener(getTenantId(), getSelfId(), listener);
    }

    @Override
    public void addDeviceProfileListeners(Consumer<DeviceProfile> profileListener, BiConsumer<DeviceId, DeviceProfile> deviceListener) {
        mainCtx.getDeviceProfileCache().addListener(getTenantId(), getSelfId(), profileListener, deviceListener);
    }

    @Override
    public void addAssetProfileListeners(Consumer<AssetProfile> profileListener, BiConsumer<AssetId, AssetProfile> assetListener) {
        mainCtx.getAssetProfileCache().addListener(getTenantId(), getSelfId(), profileListener, assetListener);
    }

    @Override
    public void removeListeners() {
        mainCtx.getDeviceProfileCache().removeListener(getTenantId(), getSelfId());
        mainCtx.getAssetProfileCache().removeListener(getTenantId(), getSelfId());
        mainCtx.getTenantProfileCache().removeListener(getTenantId(), getSelfId());
    }

    @Override
    public TenantProfile getTenantProfile() {
        return mainCtx.getTenantProfileCache().get(getTenantId());
    }

    @Override
    public WidgetsBundleService getWidgetBundleService() {
        return mainCtx.getWidgetsBundleService();
    }

    @Override
    public WidgetTypeService getWidgetTypeService() {
        return mainCtx.getWidgetTypeService();
    }

    @Override
    public RuleEngineApiUsageStateService getRuleEngineApiUsageStateService() {
        return mainCtx.getApiUsageStateService();
    }

    @Override
    public EntityService getEntityService() {
        return mainCtx.getEntityService();
    }

    @Override
    public AuditLogService getAuditLogService() {
        return mainCtx.getAuditLogService();
    }

    @Override
    public ConverterService getConverterService() {
        return mainCtx.getConverterService();
    }

    @Override
    public SchedulerEventService getSchedulerEventService() {
        return mainCtx.getSchedulerEventService();
    }

    @Override
    public SecretService getSecretService() {
        return mainCtx.getSecretService();
    }

    @Override
    public AgentService getAgentService() {
        return mainCtx.getAgentService();
    }

    @Override
    public AgentApplicationService getAgentApplicationService() {
        return mainCtx.getAgentApplicationService();
    }

    @Override
    public AgentAppEventService getAgentAppEventService() {
        return mainCtx.getAgentAppEventService();
    }

    @Override
    public AgentAppUnitService getAgentAppUnitService() {
        return mainCtx.getAgentAppUnitService();
    }

    @Override
    public AgentAppProfileService getAgentAppProfileService() {
        return mainCtx.getAgentAppProfileService();
    }

    @Override
    public AgentProfileService getAgentProfileService() {
        return mainCtx.getAgentProfileService();
    }

    @Override
    public AgentBulkActionService getAgentBulkActionService() {
        return mainCtx.getAgentBulkActionService();
    }

    @Override
    public DeviceGroupOtaPackageService getDeviceGroupOtaPackageService() {
        return mainCtx.getDeviceGroupOtaPackageService();
    }

    @Override
    public RuleEngineAiChatModelService getAiChatModelService() {
        return mainCtx.getAiChatModelService();
    }

    @Override
    public AiModelService getAiModelService() {
        return mainCtx.getAiModelService();
    }

    @Override
    public MqttClientSettings getMqttClientSettings() {
        return mainCtx.getMqttClientSettings();
    }

    @Override
    public ScHttpClientSettings getScHttpClientSettings() {
        return mainCtx.getScHttpClientSettings();
    }

    private ScMsgMetaData getActionMetaData(RuleNodeId ruleNodeId) {
        ScMsgMetaData metaData = new ScMsgMetaData();
        metaData.putValue("ruleNodeId", ruleNodeId.toString());
        return metaData;
    }

    @Override
    public void schedule(Runnable runnable, long delay, TimeUnit timeUnit) {
        mainCtx.getScheduler().schedule(runnable, delay, timeUnit);
    }

    @Override
    public void checkTenantEntity(EntityId entityId) throws ScNodeException {
        TenantId actualTenantId = TenantIdLoader.findTenantId(this, entityId);
        if (!getTenantId().equals(actualTenantId)) {
            throw new ScNodeException("Entity with id: '" + entityId + "' specified in the configuration doesn't belong to the current tenant.", true);
        }
    }

    @Override
    public <E extends HasId<I> & HasTenantId, I extends EntityId> void checkTenantOrSystemEntity(E entity) throws ScNodeException {
        TenantId actualTenantId = entity.getTenantId();
        if (!getTenantId().equals(actualTenantId) && !actualTenantId.isSysTenantId()) {
            throw new ScNodeException("Entity with id: '" + entity.getId() + "' specified in the configuration doesn't belong to the current or system tenant.", true);
        }
    }

    private static String getFailureMessage(Throwable th) {
        String failureMessage;
        if (th != null) {
            if (!StringUtils.isEmpty(th.getMessage())) {
                failureMessage = th.getMessage();
            } else {
                failureMessage = th.getClass().getSimpleName();
            }
        } else {
            failureMessage = null;
        }
        return failureMessage;
    }

    private void persistDebugOutput(ScMsg msg, String relationType) {
        persistDebugOutput(msg, Set.of(relationType));
    }

    private void persistDebugOutput(ScMsg msg, Set<String> relationTypes) {
        persistDebugOutput(msg, relationTypes, null, null);
    }

    private void persistDebugOutput(ScMsg msg, Set<String> relationTypes, Throwable error, String failureMessage) {
        RuleNode ruleNode = nodeCtx.getSelf();
        if (DebugModeUtil.isDebugAllAvailable(ruleNode)) {
            relationTypes.forEach(relationType -> mainCtx.persistDebugOutput(getTenantId(), ruleNode.getId(), msg, relationType, error, failureMessage));
        } else if (DebugModeUtil.isDebugFailuresAvailable(ruleNode, relationTypes)) {
            mainCtx.persistDebugOutput(getTenantId(), ruleNode.getId(), msg, ScNodeConnectionType.FAILURE, error, failureMessage);
        }
    }

}
