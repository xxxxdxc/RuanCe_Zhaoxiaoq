// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.api;

import io.netty.channel.EventLoopGroup;
import com.sconnect.common.util.ExecutorProvider;
import com.sconnect.common.util.ListeningExecutor;
import com.sconnect.rule.engine.api.notification.SlackService;
import com.sconnect.rule.engine.api.sms.SmsSenderFactory;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.HasTenantId;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.rule.RuleNode;
import com.sconnect.server.common.data.rule.RuleNodeState;
import com.sconnect.server.common.data.script.ScriptLanguage;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.dao.ai.AiModelService;
import com.sconnect.server.dao.alarm.AlarmCommentService;
import com.sconnect.server.dao.asset.AssetProfileService;
import com.sconnect.server.dao.asset.AssetService;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.audit.AuditLogService;
import com.sconnect.server.dao.cassandra.CassandraCluster;
import com.sconnect.server.dao.cf.CalculatedFieldService;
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
import com.sconnect.server.dao.ota.OtaPackageService;
import com.sconnect.server.dao.ota.OtaPackageStateService;
import com.sconnect.server.dao.pat.ApiKeyService;
import com.sconnect.server.dao.queue.QueueService;
import com.sconnect.server.dao.queue.QueueStatsService;
import com.sconnect.server.dao.relation.RelationService;
import com.sconnect.server.dao.resource.ResourceService;
import com.sconnect.server.dao.resource.ScResourceDataCache;
import com.sconnect.server.dao.rule.RuleChainService;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.dao.timeseries.TimeseriesService;
import com.sconnect.server.dao.user.UserService;
import com.sconnect.server.dao.widget.WidgetTypeService;
import com.sconnect.server.dao.widget.WidgetsBundleService;

import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Created by ashvayka on 13.01.18.
 */
public interface ScContext {

    /*
     *
     *  METHODS TO CONTROL THE MESSAGE FLOW
     *
     */

    /**
     * Indicates that message was successfully processed by the rule node.
     * Sends message to all Rule Nodes in the Rule Chain
     * that are connected to the current Rule Node using "Success" relationType.
     *
     * @param msg
     */
    void tellSuccess(ScMsg msg);

    /**
     * Sends message to all Rule Nodes in the Rule Chain
     * that are connected to the current Rule Node using specified relationType.
     *
     * @param msg
     * @param relationType
     */
    void tellNext(ScMsg msg, String relationType);

    /**
     * Sends message to all Rule Nodes in the Rule Chain
     * that are connected to the current Rule Node using one of specified relationTypes.
     *
     * @param msg
     * @param relationTypes
     */
    void tellNext(ScMsg msg, Set<String> relationTypes);

    /**
     * Sends message to the current Rule Node with specified delay in milliseconds.
     * Note: this message is not queued and may be lost in case of a server restart.
     *
     * @param msg
     */
    void tellSelf(ScMsg msg, long delayMs);

    /**
     * Notifies Rule Engine about failure to process current message.
     *
     * @param msg - message
     * @param th  - exception
     */
    void tellFailure(ScMsg msg, Throwable th);

    /**
     * Puts new message to queue from ScMsg for processing by the Root Rule Chain
     *
     * @param msg - message
     */
    void enqueue(ScMsg msg, Runnable onSuccess, Consumer<Throwable> onFailure);

    /**
     * Puts new message to custom queue for processing
     *
     * @param msg - message
     */
    void enqueue(ScMsg msg, String queueName, Runnable onSuccess, Consumer<Throwable> onFailure);

    /**
     * Sends message to the nested rule chain.
     * Fails processing of the message if the nested rule chain is not found.
     *
     * @param msg - the message
     * @param ruleChainId - the id of a nested rule chain
     */
    void input(ScMsg msg, RuleChainId ruleChainId);

    /**
     * Sends message to the caller rule chain.
     * Acknowledge the message if no caller rule chain is present in processing stack
     *
     * @param msg - the message
     * @param relationType - the relation type that will be used to route messages in the caller rule chain
     */
    void output(ScMsg msg, String relationType);

    void enqueueForTellFailure(ScMsg msg, String failureMessage);

    void enqueueForTellFailure(ScMsg scMsg, Throwable t);

    void enqueueForTellNext(ScMsg msg, String relationType);

    void enqueueForTellNext(ScMsg msg, Set<String> relationTypes);

    void enqueueForTellNext(ScMsg msg, String relationType, Runnable onSuccess, Consumer<Throwable> onFailure);

    void enqueueForTellNext(ScMsg msg, Set<String> relationTypes, Runnable onSuccess, Consumer<Throwable> onFailure);

    void enqueueForTellNext(ScMsg msg, String queueName, String relationType, Runnable onSuccess, Consumer<Throwable> onFailure);

    void enqueueForTellNext(ScMsg msg, String queueName, Set<String> relationTypes, Runnable onSuccess, Consumer<Throwable> onFailure);

    void ack(ScMsg scMsg);

    /**
     * Creates a new ScMsg instance with the specified parameters.
     *
     * <p><strong>Deprecated:</strong> This method is deprecated since version 3.6.0 and should only be used when you need to
     * specify a custom message type that doesn't exist in the {@link ScMsgType} enum. For standard message types,
     * it is recommended to use the {@link #newMsg(String, ScMsgType, EntityId, CustomerId, ScMsgMetaData, String)}
     * method instead.</p>
     *
     * @param queueName   the name of the queue where the message will be sent
     * @param type        the type of the message
     * @param originator  the originator of the message
     * @param customerId  the ID of the customer associated with the message
     * @param metaData    the metadata of the message
     * @param data        the data of the message
     * @return new ScMsg instance
     */
    @Deprecated(since = "3.6.0")
    ScMsg newMsg(String queueName, String type, EntityId originator, CustomerId customerId, ScMsgMetaData metaData, String data);

    @Deprecated(since = "3.6.0", forRemoval = true)
    ScMsg transformMsg(ScMsg origMsg, String type, EntityId originator, ScMsgMetaData metaData, String data);

    ScMsg newMsg(String queueName, ScMsgType type, EntityId originator, ScMsgMetaData metaData, String data);

    ScMsg newMsg(String queueName, ScMsgType type, EntityId originator, CustomerId customerId, ScMsgMetaData metaData, String data);

    ScMsg transformMsg(ScMsg origMsg, ScMsgType type, EntityId originator, ScMsgMetaData metaData, String data);

    ScMsg transformMsg(ScMsg origMsg, ScMsgMetaData metaData, String data);

    ScMsg transformMsgOriginator(ScMsg origMsg, EntityId originator);

    ScMsg customerCreatedMsg(Customer customer, RuleNodeId ruleNodeId);

    ScMsg deviceCreatedMsg(Device device, RuleNodeId ruleNodeId);

    ScMsg assetCreatedMsg(Asset asset, RuleNodeId ruleNodeId);

    @Deprecated(since = "3.6.0", forRemoval = true)
    ScMsg alarmActionMsg(Alarm alarm, RuleNodeId ruleNodeId, String action);

    ScMsg alarmActionMsg(Alarm alarm, RuleNodeId ruleNodeId, ScMsgType actionMsgType);

    ScMsg attributesUpdatedActionMsg(EntityId originator, RuleNodeId ruleNodeId, String scope, List<AttributeKvEntry> attributes);

    ScMsg attributesDeletedActionMsg(EntityId originator, RuleNodeId ruleNodeId, String scope, List<String> keys);

    /*
     *
     *  METHODS TO PROCESS THE MESSAGES
     *
     */

    void schedule(Runnable runnable, long delay, TimeUnit timeUnit);

    void checkTenantEntity(EntityId entityId) throws ScNodeException;

    <E extends HasId<I> & HasTenantId, I extends EntityId> void checkTenantOrSystemEntity(E entity) throws ScNodeException;

    boolean isLocalEntity(EntityId entityId);

    RuleNodeId getSelfId();

    RuleNode getSelf();

    String getRuleChainName();

    String getQueueName();

    TenantId getTenantId();

    AttributesService getAttributesService();

    CustomerService getCustomerService();

    TenantService getTenantService();

    UserService getUserService();

    AssetService getAssetService();

    DeviceService getDeviceService();

    DeviceProfileService getDeviceProfileService();

    AssetProfileService getAssetProfileService();

    DeviceCredentialsService getDeviceCredentialsService();

    DeviceStateManager getDeviceStateManager();

    String getDeviceStateNodeRateLimitConfig();

    ScClusterService getClusterService();

    DashboardService getDashboardService();

    RuleEngineAlarmService getAlarmService();

    AlarmCommentService getAlarmCommentService();

    RuleChainService getRuleChainService();

    RuleEngineRpcService getRpcService();

    RuleEngineTelemetryService getTelemetryService();

    TimeseriesService getTimeseriesService();

    RelationService getRelationService();

    EntityViewService getEntityViewService();

    ResourceService getResourceService();

    ScResourceDataCache getScResourceDataCache();

    OtaPackageService getOtaPackageService();

    OtaPackageStateService getOtaPackageStateService();

    RuleEngineDeviceProfileCache getDeviceProfileCache();

    RuleEngineAssetProfileCache getAssetProfileCache();

    EdgeService getEdgeService();

    EdgeEventService getEdgeEventService();

    QueueService getQueueService();

    QueueStatsService getQueueStatsService();

    ListeningExecutor getMailExecutor();

    ListeningExecutor getSmsExecutor();

    ListeningExecutor getDbCallbackExecutor();

    ListeningExecutor getExternalCallExecutor();

    ListeningExecutor getNotificationExecutor();

    ExecutorProvider getPubSubRuleNodeExecutorProvider();

    MailService getMailService();

    SmsService getSmsService();

    SmsSenderFactory getSmsSenderFactory();

    NotificationCenter getNotificationCenter();

    NotificationTargetService getNotificationTargetService();

    NotificationTemplateService getNotificationTemplateService();

    NotificationRequestService getNotificationRequestService();

    NotificationRuleService getNotificationRuleService();

    OAuth2ClientService getOAuth2ClientService();

    DomainService getDomainService();

    MobileAppService getMobileAppService();

    MobileAppBundleService getMobileAppBundleService();

    SlackService getSlackService();

    CalculatedFieldService getCalculatedFieldService();

    RuleEngineCalculatedFieldQueueService getCalculatedFieldQueueService();

    JobService getJobService();

    JobManager getJobManager();

    ApiKeyService getApiKeyService();

    boolean isExternalNodeForceAck();

    /**
     * Creates JS Script Engine
     * @deprecated
     * <p> Use {@link #createScriptEngine} instead.
     *
     */
    @Deprecated
    ScriptEngine createJsScriptEngine(String script, String... argNames);

    ScriptEngine createScriptEngine(ScriptLanguage scriptLang, String script, String... argNames);

    EventService getEventService();

    /**
     * This context is available only in SConnect PE.
     */
    ScPeContext getPeContext();

    String getServiceId();

    EventLoopGroup getSharedEventLoop();

    CassandraCluster getCassandraCluster();

    ScResultSetFuture submitCassandraReadTask(CassandraStatementTask task);

    ScResultSetFuture submitCassandraWriteTask(CassandraStatementTask task);

    PageData<RuleNodeState> findRuleNodeStates(PageLink pageLink);

    RuleNodeState findRuleNodeStateForEntity(EntityId entityId);

    void removeRuleNodeStateForEntity(EntityId entityId);

    RuleNodeState saveRuleNodeState(RuleNodeState state);

    void clearRuleNodeStates();

    void addTenantProfileListener(Consumer<TenantProfile> listener);

    void addDeviceProfileListeners(Consumer<DeviceProfile> listener, BiConsumer<DeviceId, DeviceProfile> deviceListener);

    void addAssetProfileListeners(Consumer<AssetProfile> listener, BiConsumer<AssetId, AssetProfile> assetListener);

    void removeListeners();

    TenantProfile getTenantProfile();

    WidgetsBundleService getWidgetBundleService();

    WidgetTypeService getWidgetTypeService();

    RuleEngineApiUsageStateService getRuleEngineApiUsageStateService();

    EntityService getEntityService();

    AuditLogService getAuditLogService();

    RuleEngineAiChatModelService getAiChatModelService();

    AiModelService getAiModelService();

    // Configuration parameters for the MQTT client that is used in the MQTT node and Azure IoT hub node

    MqttClientSettings getMqttClientSettings();

    // Server-level safety caps for the HTTP client used by the REST API Call rule node (read from sconnect.yml)

    default ScHttpClientSettings getScHttpClientSettings() {
        return ScHttpClientSettings.DEFAULT;
    }

}
