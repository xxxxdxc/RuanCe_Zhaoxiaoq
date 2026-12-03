// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.actors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import jakarta.annotation.Nullable;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.DebugModeUtil;
import com.sconnect.common.util.EventUtil;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.SsrfProtectionValidator;
import com.sconnect.rule.engine.api.DashboardReportService;
import com.sconnect.rule.engine.api.DeviceStateManager;
import com.sconnect.rule.engine.api.JobManager;
import com.sconnect.rule.engine.api.MailService;
import com.sconnect.rule.engine.api.MqttClientSettings;
import com.sconnect.rule.engine.api.ScHttpClientSettings;
import com.sconnect.rule.engine.api.NotificationCenter;
import com.sconnect.rule.engine.api.RuleEngineAiChatModelService;
import com.sconnect.rule.engine.api.SmsService;
import com.sconnect.rule.engine.api.notification.SlackService;
import com.sconnect.rule.engine.api.sms.SmsSenderFactory;
import com.sconnect.script.api.js.JsInvokeService;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.actors.calculatedField.CalculatedFieldException;
import com.sconnect.server.actors.service.ActorService;
import com.sconnect.server.actors.tenant.DebugScRateLimits;
import com.sconnect.server.cache.limits.RateLimitService;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.event.CalculatedFieldDebugEvent;
import com.sconnect.server.common.data.event.ErrorEvent;
import com.sconnect.server.common.data.event.LifecycleEvent;
import com.sconnect.server.common.data.event.RuleChainDebugEvent;
import com.sconnect.server.common.data.event.RuleNodeDebugEvent;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.kv.BaseAttributeKvEntry;
import com.sconnect.server.common.data.kv.JsonDataEntry;
import com.sconnect.server.common.data.limit.LimitedApi;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.data.rule.RuleNode;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.notification.NotificationRuleProcessor;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.msg.tools.ScRateLimits;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.dao.ai.AiModelService;
import com.sconnect.server.dao.alarm.AlarmCommentService;
import com.sconnect.server.dao.asset.AssetProfileService;
import com.sconnect.server.dao.asset.AssetService;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.audit.AuditLogService;
import com.sconnect.server.dao.blob.BlobEntityService;
import com.sconnect.server.dao.cassandra.CassandraCluster;
import com.sconnect.server.dao.cf.CalculatedFieldService;
import com.sconnect.server.dao.component.ComponentDescriptorService;
import com.sconnect.server.dao.converter.ConverterService;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.dashboard.DashboardService;
import com.sconnect.server.dao.device.ClaimDevicesService;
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
import com.sconnect.server.dao.nosql.CassandraBufferedRateReadExecutor;
import com.sconnect.server.dao.nosql.CassandraBufferedRateWriteExecutor;
import com.sconnect.server.dao.notification.NotificationRequestService;
import com.sconnect.server.dao.notification.NotificationRuleService;
import com.sconnect.server.dao.notification.NotificationTargetService;
import com.sconnect.server.dao.notification.NotificationTemplateService;
import com.sconnect.server.dao.oauth2.OAuth2ClientService;
import com.sconnect.server.dao.ota.DeviceGroupOtaPackageService;
import com.sconnect.server.dao.ota.OtaPackageService;
import com.sconnect.server.dao.agent.AgentAppEventService;
import com.sconnect.server.dao.agent.AgentAppProfileService;
import com.sconnect.server.dao.agent.AgentAppUnitService;
import com.sconnect.server.dao.agent.AgentApplicationService;
import com.sconnect.server.dao.agent.AgentBulkActionService;
import com.sconnect.server.dao.agent.AgentProfileService;
import com.sconnect.server.dao.agent.AgentService;
import com.sconnect.server.dao.ota.OtaPackageStateService;
import com.sconnect.server.dao.owner.OwnerService;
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
import com.sconnect.server.dao.rule.RuleNodeStateService;
import com.sconnect.server.dao.scheduler.SchedulerEventService;
import com.sconnect.server.dao.secret.SecretConfigurationService;
import com.sconnect.server.dao.secret.SecretService;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.dao.tenant.TenantProfileService;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.dao.timeseries.TimeseriesService;
import com.sconnect.server.dao.usagerecord.ApiLimitService;
import com.sconnect.server.dao.user.UserService;
import com.sconnect.server.dao.widget.WidgetTypeService;
import com.sconnect.server.dao.widget.WidgetsBundleService;
import com.sconnect.server.queue.discovery.DiscoveryService;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.settings.ScQueueCalculatedFieldSettings;
import com.sconnect.server.service.apiusage.ScApiUsageStateService;
import com.sconnect.server.service.cf.CalculatedFieldProcessingService;
import com.sconnect.server.service.cf.CalculatedFieldQueueService;
import com.sconnect.server.service.cf.CalculatedFieldStateService;
import com.sconnect.server.service.component.ComponentDiscoveryService;
import com.sconnect.server.service.converter.DataConverterService;
import com.sconnect.server.service.edge.rpc.EdgeRpcService;
import com.sconnect.server.service.entitiy.entityview.ScEntityViewService;
import com.sconnect.server.service.executors.DbCallbackExecutorService;
import com.sconnect.server.service.executors.ExternalCallExecutorService;
import com.sconnect.server.service.executors.NotificationExecutorService;
import com.sconnect.server.service.executors.PubSubRuleNodeExecutorProvider;
import com.sconnect.server.service.executors.SharedEventLoopGroupService;
import com.sconnect.server.service.integration.PlatformIntegrationService;
import com.sconnect.server.service.integration.ScIntegrationDownlinkService;
import com.sconnect.server.service.mail.MailExecutorService;
import com.sconnect.server.service.profile.ScAssetProfileCache;
import com.sconnect.server.service.profile.ScDeviceProfileCache;
import com.sconnect.server.service.rpc.ScCoreDeviceRpcService;
import com.sconnect.server.service.rpc.ScRpcService;
import com.sconnect.server.service.rpc.ScRuleEngineDeviceRpcService;
import com.sconnect.server.service.ruleengine.RuleEngineCallService;
import com.sconnect.server.service.security.permission.OwnersCacheService;
import com.sconnect.server.service.session.DeviceSessionCacheService;
import com.sconnect.server.service.sms.SmsExecutorService;
import com.sconnect.server.service.state.DeviceStateService;
import com.sconnect.server.service.telemetry.AlarmSubscriptionService;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;
import com.sconnect.server.service.transport.ScCoreToTransportService;
import com.sconnect.server.utils.DebugModeRateLimitsConfig;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class ActorSystemContext {

    private static final FutureCallback<Void> RULE_CHAIN_DEBUG_EVENT_ERROR_CALLBACK = new FutureCallback<>() {
        @Override
        public void onSuccess(@Nullable Void event) {

        }

        @Override
        public void onFailure(Throwable th) {
            log.error("Could not save debug Event for Rule Chain", th);
        }
    };
    private static final FutureCallback<Void> RULE_NODE_DEBUG_EVENT_ERROR_CALLBACK = new FutureCallback<>() {
        @Override
        public void onSuccess(@Nullable Void event) {

        }

        @Override
        public void onFailure(Throwable th) {
            log.error("Could not save debug Event for Node", th);
        }
    };

    private static final FutureCallback<Void> CALCULATED_FIELD_DEBUG_EVENT_ERROR_CALLBACK = new FutureCallback<>() {
        @Override
        public void onSuccess(@Nullable Void event) {

        }

        @Override
        public void onFailure(Throwable th) {
            log.error("Could not save debug Event for Calculated Field", th);
        }
    };

    private final ConcurrentMap<TenantId, DebugScRateLimits> debugPerTenantLimits = new ConcurrentHashMap<>();

    public ConcurrentMap<TenantId, DebugScRateLimits> getDebugPerTenantLimits() {
        return debugPerTenantLimits;
    }

    @Autowired
    @Getter
    private ScApiUsageStateService apiUsageStateService;

    @Autowired
    @Getter
    private ScApiUsageReportClient apiUsageClient;

    @Autowired
    @Getter
    @Setter
    private ScServiceInfoProvider serviceInfoProvider;

    @Getter
    @Setter
    private ActorService actorService;

    @Autowired
    @Getter
    @Setter
    private ComponentDiscoveryService componentService;

    @Autowired
    @Getter
    @Setter
    private ComponentDescriptorService componentDescriptorService;

    @Autowired
    @Getter
    private DiscoveryService discoveryService;

    @Autowired
    @Getter
    private DeviceService deviceService;

    @Autowired
    @Getter
    private DeviceProfileService deviceProfileService;

    @Autowired
    @Getter
    private AssetProfileService assetProfileService;

    @Autowired
    @Getter
    private DeviceCredentialsService deviceCredentialsService;

    @Autowired(required = false)
    @Getter
    private DeviceStateManager deviceStateManager;

    @Autowired
    @Getter
    private ScTenantProfileCache tenantProfileCache;

    @Autowired
    @Getter
    private ScDeviceProfileCache deviceProfileCache;

    @Autowired
    @Getter
    private ScAssetProfileCache assetProfileCache;

    @Autowired
    @Getter
    private AssetService assetService;

    @Autowired
    @Getter
    private DashboardService dashboardService;

    @Autowired
    @Getter
    private TenantService tenantService;

    @Autowired
    @Getter
    private TenantProfileService tenantProfileService;

    @Autowired
    @Getter
    private CustomerService customerService;

    @Autowired
    @Getter
    private UserService userService;

    @Autowired
    @Getter
    private RuleChainService ruleChainService;

    @Autowired
    @Getter
    private RuleNodeStateService ruleNodeStateService;

    @Autowired
    @Getter
    private PartitionService partitionService;

    @Autowired
    @Getter
    private ScClusterService clusterService;

    @Autowired
    @Getter
    private ScIntegrationDownlinkService downlinkService;

    @Autowired
    @Getter
    private TimeseriesService tsService;

    @Autowired
    @Getter
    private AttributesService attributesService;

    @Autowired
    @Getter
    private EventService eventService;

    @Autowired
    @Getter
    private RelationService relationService;

    @Autowired
    @Getter
    private AuditLogService auditLogService;

    @Autowired
    @Getter
    private RuleEngineAiChatModelService aiChatModelService;

    @Autowired
    @Getter
    private AiModelService aiModelService;

    @Autowired
    @Getter
    private EntityViewService entityViewService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private ScEntityViewService scEntityViewService;

    @Autowired
    @Getter
    private TelemetrySubscriptionService tsSubService;

    @Autowired
    @Getter
    private AlarmSubscriptionService alarmService;

    @Autowired
    @Getter
    private AlarmCommentService alarmCommentService;

    @Autowired
    @Getter
    private JsInvokeService jsInvokeService;

    @Autowired(required = false)
    @Getter
    private ScExpressionInvokeService scExpressionInvokeService;

    @Autowired
    @Getter
    private MailExecutorService mailExecutor;

    @Autowired
    @Getter
    private ConverterService converterService;

    @Autowired
    @Getter
    private IntegrationService integrationService;

    @Autowired
    @Getter
    private EntityGroupService entityGroupService;

    @Autowired
    @Getter
    private DashboardReportService dashboardReportService;

    @Autowired
    @Getter
    private BlobEntityService blobEntityService;

    @Autowired
    @Getter
    private ReportTemplateService reportTemplateService;

    @Autowired
    @Getter
    private ReportService reportService;

    @Autowired
    @Getter
    private GroupPermissionService groupPermissionService;

    @Autowired
    @Getter
    private RoleService roleService;

    @Autowired
    @Getter
    private SmsExecutorService smsExecutor;

    @Autowired
    @Getter
    private DbCallbackExecutorService dbCallbackExecutor;

    @Autowired
    @Getter
    private ExternalCallExecutorService externalCallExecutorService;

    @Autowired
    @Getter
    private NotificationExecutorService notificationExecutor;

    @Lazy
    @Autowired
    @Getter
    private PubSubRuleNodeExecutorProvider pubSubRuleNodeExecutorProvider;

    @Autowired
    @Getter
    private SharedEventLoopGroupService sharedEventLoopGroupService;

    @Autowired
    @Getter
    private MailService mailService;

    @Autowired
    @Getter
    private SmsService smsService;

    @Autowired
    @Getter
    private SmsSenderFactory smsSenderFactory;

    @Autowired
    @Getter
    private NotificationCenter notificationCenter;

    @Autowired
    @Getter
    private NotificationRuleProcessor notificationRuleProcessor;

    @Autowired
    @Getter
    private NotificationTargetService notificationTargetService;

    @Autowired
    @Getter
    private NotificationTemplateService notificationTemplateService;

    @Autowired
    @Getter
    private NotificationRequestService notificationRequestService;

    @Autowired
    @Getter
    private NotificationRuleService notificationRuleService;

    @Autowired
    @Getter
    private OAuth2ClientService oAuth2ClientService;

    @Autowired
    @Getter
    private DomainService domainService;

    @Autowired
    @Getter
    private MobileAppService mobileAppService;

    @Autowired
    @Getter
    private MobileAppBundleService mobileAppBundleService;

    @Autowired
    @Getter
    private SlackService slackService;

    @Autowired
    @Getter
    private CalculatedFieldService calculatedFieldService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private ClaimDevicesService claimDevicesService;

    //TODO: separate context for ScCore and ScRuleEngine
    @Autowired(required = false)
    @Getter
    private DeviceStateService deviceStateService;

    @Autowired(required = false)
    @Getter
    private DeviceSessionCacheService deviceSessionCacheService;

    @Autowired(required = false)
    @Getter
    private ScCoreToTransportService scCoreToTransportService;

    @Autowired
    @Getter
    private RuleEngineCallService ruleEngineCallService;

    @Autowired
    @Getter
    private OwnersCacheService ownersCacheService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private ApiLimitService apiLimitService;

    @Autowired(required = false)
    @Getter
    private RateLimitService rateLimitService;

    @Autowired(required = false)
    @Getter
    private DebugModeRateLimitsConfig debugModeRateLimitsConfig;

    @Lazy
    @Autowired(required = false)
    @Getter
    private ScQueueCalculatedFieldSettings calculatedFieldSettings;

    /**
     * The following Service will be null if we operate in sc-core mode
     */
    @Lazy
    @Autowired(required = false)
    @Getter
    private ScRuleEngineDeviceRpcService scRuleEngineDeviceRpcService;

    /**
     * The following Service will be null if we operate in sc-rule-engine mode
     */
    @Lazy
    @Autowired(required = false)
    @Getter
    private ScCoreDeviceRpcService scCoreDeviceRpcService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private PlatformIntegrationService platformIntegrationService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private DataConverterService dataConverterService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private EdgeService edgeService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private EdgeEventService edgeEventService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private EdgeRpcService edgeRpcService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private ResourceService resourceService;

    @Autowired
    @Getter
    private ScResourceDataCache resourceDataCache;

    @Lazy
    @Autowired(required = false)
    @Getter
    private OtaPackageService otaPackageService;

    @Autowired
    @Getter
    private OtaPackageStateService otaPackageStateService;

    @Autowired
    @Getter
    private DeviceGroupOtaPackageService deviceGroupOtaPackageService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private ScRpcService scRpcService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private QueueService queueService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private QueueStatsService queueStatsService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private WidgetsBundleService widgetsBundleService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private WidgetTypeService widgetTypeService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private EntityService entityService;

    @Autowired(required = false)
    @Getter
    private SchedulerEventService schedulerEventService;

    @Lazy
    @Autowired(required = false)
    @Getter
    private CalculatedFieldProcessingService calculatedFieldProcessingService;

    @Autowired(required = false)
    @Getter
    private CalculatedFieldStateService calculatedFieldStateService;

    @Autowired(required = false)
    @Getter
    private CalculatedFieldQueueService calculatedFieldQueueService;

    @Autowired
    @Getter
    private JobService jobService;

    @Autowired
    @Getter
    private JobManager jobManager;

    @Autowired
    @Getter
    private SecretConfigurationService secretConfigurationService;

    @Autowired
    @Getter
    private SecretService secretService;

    @Autowired
    @Getter
    private OwnerService ownerService;

    @Autowired
    @Getter
    private ApiKeyService apiKeyService;

    @Autowired
    @Getter
    private AgentService agentService;

    @Autowired
    @Getter
    private AgentApplicationService agentApplicationService;

    @Autowired
    @Getter
    private AgentAppEventService agentAppEventService;

    @Autowired
    @Getter
    private AgentAppUnitService agentAppUnitService;

    @Autowired
    @Getter
    private AgentAppProfileService agentAppProfileService;

    @Autowired
    @Getter
    private AgentProfileService agentProfileService;

    @Autowired
    @Getter
    private AgentBulkActionService agentBulkActionService;

    @Value("${actors.session.max_concurrent_sessions_per_device:1}")
    @Getter
    private int maxConcurrentSessionsPerDevice;

    @Value("${actors.session.sync.timeout:10000}")
    @Getter
    private long syncSessionTimeout;

    @Value("${actors.rule.chain.error_persist_frequency:3000}")
    @Getter
    private long ruleChainErrorPersistFrequency;

    @Value("${actors.rule.node.error_persist_frequency:3000}")
    @Getter
    private long ruleNodeErrorPersistFrequency;

    @Value("${actors.statistics.enabled:true}")
    @Getter
    private boolean statisticsEnabled;

    @Value("${actors.statistics.persist_frequency:3600000}")
    @Getter
    private long statisticsPersistFrequency;

    @Value("${edges.enabled:true}")
    @Getter
    private boolean edgesEnabled;

    @Value("${cache.type:caffeine}")
    @Getter
    private String cacheType;

    @Getter
    private boolean localCacheType;

    @Value("${actors.rule.external.ssrf_protection_enabled:false}")
    private boolean ssrfProtectionEnabled;

    @Value("${actors.rule.external.ssrf_additional_blocked_hosts:}")
    private List<String> ssrfAdditionalBlockedHosts;

    @Value("${actors.rule.external.ssrf_allowed_hosts:}")
    private List<String> ssrfAllowedHosts;

    @PostConstruct
    public void init() {
        this.localCacheType = "caffeine".equals(cacheType);
        SsrfProtectionValidator.setEnabled(ssrfProtectionEnabled);
        SsrfProtectionValidator.setAdditionalBlockedHosts(ssrfAdditionalBlockedHosts);
        SsrfProtectionValidator.setAllowedHosts(ssrfAllowedHosts);
        if (!ssrfProtectionEnabled) {
            log.warn("SSRF protection for external rule nodes is DISABLED. This allows rule chains to make HTTP requests to " +
                    "internal/private network addresses including cloud metadata endpoints. It is strongly recommended to " +
                    "enable SSRF protection by setting SSRF_PROTECTION_ENABLED=true. If your rule chains need to access " +
                    "devices on local networks, use SSRF_ALLOWED_HOSTS to whitelist specific addresses or ranges.");
        }
    }

    @Value("${actors.tenant.create_components_on_init:true}")
    @Getter
    private boolean tenantComponentsInitEnabled;

    @Value("${actors.rule.allow_system_mail_service:true}")
    @Getter
    private boolean allowSystemMailService;

    @Value("${actors.rule.allow_system_sms_service:true}")
    @Getter
    private boolean allowSystemSmsService;

    @Value("${transport.sessions.inactivity_timeout:300000}")
    @Getter
    private long sessionInactivityTimeout;

    @Value("${transport.sessions.report_timeout:3000}")
    @Getter
    private long sessionReportTimeout;

    @Value("${actors.rpc.submit_strategy:BURST}")
    @Getter
    private String rpcSubmitStrategy;

    @Value("${actors.rpc.close_session_on_rpc_delivery_timeout:false}")
    @Getter
    private boolean closeTransportSessionOnRpcDeliveryTimeout;

    @Value("${actors.rpc.response_timeout_ms:30000}")
    @Getter
    private long rpcResponseTimeout;

    @Value("${actors.rpc.max_retries:5}")
    @Getter
    private int maxRpcRetries;

    @Value("${actors.rule.external.force_ack:false}")
    @Getter
    private boolean externalNodeForceAck;

    @Value("${state.rule.node.deviceState.rateLimit:1:1,30:60,60:3600}")
    @Getter
    private String deviceStateNodeRateLimitConfig;

    @Value("${actors.calculated_fields.calculation_timeout:5}")
    @Getter
    private long cfCalculationResultTimeout;

    @Autowired
    @Getter
    private MqttClientSettings mqttClientSettings;

    @Autowired(required = false)
    @Getter
    private ScHttpClientSettings scHttpClientSettings;

    @Getter
    @Setter
    private ScActorSystem actorSystem;

    @Setter
    private ScActorRef appActor;

    @Getter
    @Setter
    private ScActorRef statsActor;

    @Autowired(required = false)
    @Getter
    private CassandraCluster cassandraCluster;

    @Autowired(required = false)
    @Getter
    private CassandraBufferedRateReadExecutor cassandraBufferedRateReadExecutor;

    @Autowired(required = false)
    @Getter
    private CassandraBufferedRateWriteExecutor cassandraBufferedRateWriteExecutor;

    @Autowired(required = false)
    @Getter
    private RedisTemplate<String, Object> redisTemplate;

    public ScheduledExecutorService getScheduler() {
        return actorSystem.getScheduler();
    }

    public void persistError(TenantId tenantId, EntityId entityId, String method, Exception e) {
        eventService.saveAsync(ErrorEvent.builder()
                .tenantId(tenantId)
                .entityId(entityId.getId())
                .serviceId(getServiceId())
                .method(method)
                .error(EventUtil.toString(e)).build());
    }

    public void persistLifecycleEvent(TenantId tenantId, EntityId entityId, ComponentLifecycleEvent lcEvent, Exception e) {
        LifecycleEvent.LifecycleEventBuilder eventBuilder = LifecycleEvent.builder()
                .tenantId(tenantId)
                .entityId(entityId.getId())
                .serviceId(getServiceId())
                .lcEventType(lcEvent.name());

        if (e != null) {
            eventBuilder.success(false).error(EventUtil.toString(e));
        } else {
            eventBuilder.success(true);
        }

        LifecycleEvent event = eventBuilder.build();

        eventService.saveAsync(event);

        if (entityId.getEntityType().equals(EntityType.INTEGRATION)) {
            String key = "integration_status_" + getServiceId().toLowerCase();

            if (event.getLcEventType().equals("STARTED") || event.getLcEventType().equals("UPDATED")) {
                ObjectNode value = JacksonUtil.newObjectNode();

                if (e == null) {
                    value.put("success", true);
                } else {
                    value.put("success", false);
                    value.put("serviceId", getServiceId());
                    value.put("error", event.getError());
                }

                AttributeKvEntry attr = new BaseAttributeKvEntry(new JsonDataEntry(key, JacksonUtil.toString(value)), event.getCreatedTime());
                attributesService.save(tenantId, entityId, AttributeScope.SERVER_SCOPE, Collections.singletonList(attr));
            } else if (event.getLcEventType().equals("STOPPED")) {
                attributesService.removeAll(tenantId, entityId, AttributeScope.SERVER_SCOPE, Collections.singletonList(key));
            }
        }
    }

    public TopicPartitionInfo resolve(ServiceType serviceType, TenantId tenantId, EntityId entityId) {
        return partitionService.resolve(serviceType, tenantId, entityId);
    }

    public TopicPartitionInfo resolve(ServiceType serviceType, String queueName, TenantId tenantId, EntityId entityId) {
        return partitionService.resolve(serviceType, queueName, tenantId, entityId);
    }

    public TopicPartitionInfo resolve(TenantId tenantId, EntityId entityId, ScMsg msg) {
        return partitionService.resolve(ServiceType.SC_RULE_ENGINE, msg.getQueueName(), tenantId, entityId, msg.getPartition());
    }

    public String getServiceId() {
        return serviceInfoProvider.getServiceId();
    }

    public void persistDebugInput(TenantId tenantId, EntityId entityId, ScMsg scMsg, String relationType) {
        persistDebugAsync(tenantId, entityId, "IN", scMsg, relationType, null, null);
    }

    public void persistDebugInput(TenantId tenantId, EntityId entityId, ScMsg scMsg, String relationType, Throwable error) {
        persistDebugAsync(tenantId, entityId, "IN", scMsg, relationType, error, null);
    }

    public void persistDebugOutput(TenantId tenantId, EntityId entityId, ScMsg scMsg, String relationType, Throwable error, String failureMessage) {
        persistDebugAsync(tenantId, entityId, "OUT", scMsg, relationType, error, failureMessage);
    }

    public void persistDebugOutput(TenantId tenantId, EntityId entityId, ScMsg scMsg, String relationType, Throwable error) {
        persistDebugAsync(tenantId, entityId, "OUT", scMsg, relationType, error, null);
    }

    public void persistDebugOutput(TenantId tenantId, EntityId entityId, ScMsg scMsg, String relationType) {
        persistDebugAsync(tenantId, entityId, "OUT", scMsg, relationType, null, null);
    }

    public void persistDebugOutputIfNeeded(TenantId tenantId, RuleNode ruleNode, ScMsg scMsg, Set<String> relationTypes, Throwable error, String failureMessage) {
        if (DebugModeUtil.isDebugAllAvailable(ruleNode)) {
            relationTypes.forEach(relationType -> persistDebugOutput(tenantId, ruleNode.getId(), scMsg, relationType, error, failureMessage));
        } else if (DebugModeUtil.isDebugFailuresAvailable(ruleNode, relationTypes)) {
            persistDebugOutput(tenantId, ruleNode.getId(), scMsg, ScNodeConnectionType.FAILURE, error, failureMessage);
        }
    }

    private void persistDebugAsync(TenantId tenantId, EntityId entityId, String type, ScMsg scMsg, String relationType, Throwable error, String failureMessage) {
        if (checkLimits(tenantId, scMsg, error)) {
            try {
                RuleNodeDebugEvent.RuleNodeDebugEventBuilder event = RuleNodeDebugEvent.builder()
                        .tenantId(tenantId)
                        .entityId(entityId.getId())
                        .serviceId(getServiceId())
                        .eventType(type)
                        .eventEntity(scMsg.getOriginator())
                        .msgId(scMsg.getId())
                        .msgType(scMsg.getType())
                        .dataType(scMsg.getDataType().name())
                        .relationType(relationType)
                        .data(scMsg.getData())
                        .metadata(JacksonUtil.toString(scMsg.getMetaData().getData()));

                if (error != null) {
                    event.error(EventUtil.toString(error));
                } else if (failureMessage != null) {
                    event.error(failureMessage);
                }

                ListenableFuture<Void> future = eventService.saveAsync(event.build());
                Futures.addCallback(future, RULE_NODE_DEBUG_EVENT_ERROR_CALLBACK, MoreExecutors.directExecutor());
            } catch (IllegalArgumentException ex) {
                log.warn("Failed to persist rule node debug message", ex);
            }
        }
    }

    private boolean checkLimits(TenantId tenantId, ScMsg scMsg, Throwable error) {
        if (debugModeRateLimitsConfig.isRuleChainDebugPerTenantLimitsEnabled()) {
            DebugScRateLimits debugScRateLimits = debugPerTenantLimits.computeIfAbsent(tenantId, id ->
                    new DebugScRateLimits(new ScRateLimits(debugModeRateLimitsConfig.getRuleChainDebugPerTenantLimitsConfiguration()), false));

            if (!debugScRateLimits.getScRateLimits().tryConsume()) {
                if (!debugScRateLimits.isRuleChainEventSaved()) {
                    persistRuleChainDebugModeEvent(tenantId, scMsg.getRuleChainId(), error);
                    debugScRateLimits.setRuleChainEventSaved(true);
                }
                if (log.isTraceEnabled()) {
                    log.trace("[{}] Tenant level debug mode rate limit detected: {}", tenantId, scMsg);
                }
                return false;
            }
        }
        return true;
    }

    private void persistRuleChainDebugModeEvent(TenantId tenantId, EntityId entityId, Throwable error) {
        RuleChainDebugEvent.RuleChainDebugEventBuilder event = RuleChainDebugEvent.builder()
                .tenantId(tenantId)
                .entityId(entityId.getId())
                .serviceId(getServiceId())
                .message("Reached debug mode rate limit!");
        if (error != null) {
            event.error(EventUtil.toString(error));
        }

        ListenableFuture<Void> future = eventService.saveAsync(event.build());
        Futures.addCallback(future, RULE_CHAIN_DEBUG_EVENT_ERROR_CALLBACK, MoreExecutors.directExecutor());
    }

    public void persistCalculatedFieldDebugError(CalculatedFieldException cfe) {
        String message;
        if (cfe.getErrorMessage() != null) {
            message = cfe.getErrorMessage();
        } else if (cfe.getCause() != null) {
            message = cfe.getCause().getMessage();
        } else {
            message = "N/A";
        }
        persistCalculatedFieldDebugEvent(cfe.getCtx().getTenantId(), cfe.getCtx().getCfId(), cfe.getEventEntity(), cfe.getArguments(), cfe.getMsgId(), cfe.getMsgType(), null, message);
    }

    public void persistCalculatedFieldDebugEvent(TenantId tenantId, CalculatedFieldId calculatedFieldId, EntityId entityId, JsonNode arguments, UUID scMsgId, String scMsgType, String result, String errorMessage) {
        if (checkLimits(tenantId)) {
            try {
                CalculatedFieldDebugEvent.CalculatedFieldDebugEventBuilder eventBuilder = CalculatedFieldDebugEvent.builder()
                        .tenantId(tenantId)
                        .entityId(calculatedFieldId.getId())
                        .serviceId(getServiceId())
                        .calculatedFieldId(calculatedFieldId)
                        .eventEntity(entityId);
                if (scMsgId != null) {
                    eventBuilder.msgId(scMsgId);
                }
                if (scMsgType != null) {
                    eventBuilder.msgType(scMsgType);
                }
                if (arguments != null && !arguments.isEmpty()) {
                    eventBuilder.arguments(JacksonUtil.toString(arguments));
                }
                if (result != null) {
                    eventBuilder.result(result);
                }
                if (errorMessage != null) {
                    eventBuilder.error(errorMessage);
                }
                CalculatedFieldDebugEvent event = eventBuilder.build();
                log.debug("Persisting calculated field debug event: {}", event);
                ListenableFuture<Void> future = eventService.saveAsync(event);
                Futures.addCallback(future, CALCULATED_FIELD_DEBUG_EVENT_ERROR_CALLBACK, MoreExecutors.directExecutor());
            } catch (IllegalArgumentException ex) {
                log.warn("Failed to persist calculated field debug message", ex);
            }
        }
    }

    private boolean checkLimits(TenantId tenantId) {
        if (debugModeRateLimitsConfig.isCalculatedFieldDebugPerTenantLimitsEnabled() &&
            !rateLimitService.checkRateLimit(LimitedApi.CALCULATED_FIELD_DEBUG_EVENTS, (Object) tenantId, debugModeRateLimitsConfig.getCalculatedFieldDebugPerTenantLimitsConfiguration())) {
            log.trace("[{}] Calculated field debug event limits exceeded!", tenantId);
            return false;
        }
        return true;
    }

    public static Exception toException(Throwable error) {
        return Exception.class.isInstance(error) ? (Exception) error : new Exception(error);
    }

    public void tell(ScActorMsg scActorMsg) {
        appActor.tell(scActorMsg);
    }

    public void tellWithHighPriority(ScActorMsg scActorMsg) {
        appActor.tellWithHighPriority(scActorMsg);
    }

    public ScheduledFuture<?> schedulePeriodicMsgWithDelay(ScActorRef ctx, ScActorMsg msg, long delayInMs, long periodInMs) {
        log.debug("Scheduling periodic msg {} every {} ms with delay {} ms", msg, periodInMs, delayInMs);
        return getScheduler().scheduleWithFixedDelay(() -> ctx.tell(msg), delayInMs, periodInMs, TimeUnit.MILLISECONDS);
    }

    public ScheduledFuture<?> scheduleMsgWithDelay(ScActorRef ctx, ScActorMsg msg, long delayInMs) {
        log.debug("Scheduling msg {} with delay {} ms", msg, delayInMs);
        if (delayInMs > 0) {
            return getScheduler().schedule(() -> ctx.tell(msg), delayInMs, TimeUnit.MILLISECONDS);
        } else {
            ctx.tell(msg);
            return null;
        }
    }

}
