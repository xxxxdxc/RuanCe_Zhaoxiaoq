// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge;

import jakarta.annotation.PreDestroy;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.server.actors.service.ActorService;
import com.sconnect.server.cache.limits.RateLimitService;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.msg.notification.NotificationRuleProcessor;
import com.sconnect.server.dao.ai.AiModelService;
import com.sconnect.server.dao.pat.ApiKeyService;
import com.sconnect.server.service.edge.rpc.processor.apikey.ApiKeyProcessor;
import com.sconnect.server.dao.alarm.AlarmCommentService;
import com.sconnect.server.dao.alarm.AlarmService;
import com.sconnect.server.dao.asset.AssetProfileService;
import com.sconnect.server.dao.asset.AssetService;
import com.sconnect.server.dao.attributes.AttributesService;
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
import com.sconnect.server.dao.edge.stats.EdgeStatsCounterService;
import com.sconnect.server.dao.encryptionkey.EncryptionService;
import com.sconnect.server.dao.entityview.EntityViewService;
import com.sconnect.server.dao.group.EntityGroupService;
import com.sconnect.server.dao.grouppermission.GroupPermissionService;
import com.sconnect.server.dao.integration.IntegrationService;
import com.sconnect.server.dao.menu.CustomMenuService;
import com.sconnect.server.dao.notification.NotificationRuleService;
import com.sconnect.server.dao.notification.NotificationTargetService;
import com.sconnect.server.dao.notification.NotificationTemplateService;
import com.sconnect.server.dao.oauth2.OAuth2ClientService;
import com.sconnect.server.dao.ota.DeviceGroupOtaPackageService;
import com.sconnect.server.dao.ota.OtaPackageService;
import com.sconnect.server.dao.queue.QueueService;
import com.sconnect.server.dao.relation.RelationService;
import com.sconnect.server.dao.report.ReportTemplateService;
import com.sconnect.server.dao.resource.ResourceService;
import com.sconnect.server.dao.role.RoleService;
import com.sconnect.server.dao.rule.RuleChainService;
import com.sconnect.server.dao.scheduler.SchedulerEventService;
import com.sconnect.server.dao.secret.SecretService;
import com.sconnect.server.dao.settings.AdminSettingsService;

import com.sconnect.server.dao.tenant.TenantProfileService;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.dao.translation.CustomTranslationService;
import com.sconnect.server.dao.user.UserService;
import com.sconnect.server.dao.widget.WidgetTypeService;
import com.sconnect.server.dao.widget.WidgetsBundleService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.CustomersHierarchyEdgeService;
import com.sconnect.server.service.edge.rpc.EdgeEventStorageSettings;
import com.sconnect.server.service.edge.rpc.EdgeRpcService;
import com.sconnect.server.service.rpc.ScRpcService;
import com.sconnect.server.service.edge.rpc.processor.EdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.ai.AiModelProcessor;
import com.sconnect.server.service.edge.rpc.processor.alarm.AlarmProcessor;
import com.sconnect.server.service.edge.rpc.processor.alarm.comment.AlarmCommentProcessor;
import com.sconnect.server.service.edge.rpc.processor.asset.AssetEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.asset.profile.AssetProfileEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.cf.CalculatedFieldProcessor;
import com.sconnect.server.service.edge.rpc.processor.converter.ConverterEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.dashboard.DashboardEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.device.DeviceEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.device.ota.DeviceOtaPackageEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.device.profile.DeviceProfileEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.edge.EdgeEntityProcessor;
import com.sconnect.server.service.edge.rpc.processor.entityview.EntityViewEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.group.EntityGroupEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.group.GroupPermissionsEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.integration.IntegrationEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.menu.CustomMenuEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.relation.RelationEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.report.ReportTemplateProcessor;
import com.sconnect.server.service.edge.rpc.processor.resource.ResourceEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.role.RoleEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.rule.RuleChainEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.rule.RuleChainMetadataEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.scheduler.SchedulerEventEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.telemetry.TelemetryEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.tenant.TenantEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.tenant.TenantProfileEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.translation.CustomTranslationEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.user.UserProcessor;
import com.sconnect.server.service.edge.rpc.processor.widget.WidgetBundleEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.widget.WidgetTypeEdgeProcessor;
import com.sconnect.server.service.edge.rpc.processor.wl.WhiteLabelingEdgeProcessor;
import com.sconnect.server.service.edge.rpc.sync.EdgeRequestsService;
import com.sconnect.server.service.executors.GrpcCallbackExecutorService;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;

@Lazy
@Data
@Slf4j
@Component
@ScCoreComponent
public class EdgeContextComponent {

    private final Map<EdgeEventType, EdgeProcessor> processorMap = new EnumMap<>(EdgeEventType.class);

    private ScheduledExecutorService edgeEventProcessingExecutorService;

    @Autowired
    public EdgeContextComponent(List<EdgeProcessor> processors,
                                @Value("${edges.scheduler_pool_size}") int schedulerPoolSize) {
        processors.forEach(processor -> {
            EdgeEventType eventType = processor.getEdgeEventType();
            if (eventType != null) {
                processorMap.put(eventType, processor);
            }
            if (EdgeEventType.WHITE_LABELING.equals(eventType)) {
                processorMap.put(EdgeEventType.LOGIN_WHITE_LABELING, processor);
                processorMap.put(EdgeEventType.MAIL_TEMPLATES, processor);
            }
        });
        this.edgeEventProcessingExecutorService = SconnectExecutors.newScheduledThreadPool(schedulerPoolSize, "edge-event-check-scheduler");
    }

    @PreDestroy
    private void destroy() {
        if (edgeEventProcessingExecutorService != null && !edgeEventProcessingExecutorService.isShutdown()) {
            edgeEventProcessingExecutorService.shutdownNow();
        }
    }

    // services
    @Autowired
    private ActorService actorService;

    @Autowired
    private TelemetrySubscriptionService tsSubService;

    @Autowired
    private AdminSettingsService adminSettingsService;

    @Autowired
    private AlarmCommentService alarmCommentService;

    @Autowired
    private AlarmService alarmService;

    @Autowired
    private AssetProfileService assetProfileService;

    @Autowired
    private AssetService assetService;

    @Autowired
    private AttributesService attributesService;

    @Autowired
    private CustomerService customerService;

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private DeviceCredentialsService deviceCredentialsService;

    @Autowired
    private DeviceProfileService deviceProfileService;

    @Autowired
    private DeviceService deviceService;

    @Autowired
    private ScRpcService scRpcService;

    @Autowired
    private DomainService domainService;

    @Autowired
    private EdgeEventService edgeEventService;

    @Autowired
    private EdgeRequestsService edgeRequestsService;

    @Autowired(required = false)
    private EdgeRpcService edgeRpcService;

    @Autowired
    private EdgeService edgeService;

    @Autowired
    private EntityViewService entityViewService;

    @Autowired
    private NotificationRuleService notificationRuleService;

    @Autowired
    private NotificationTargetService notificationTargetService;

    @Autowired
    private NotificationTemplateService notificationTemplateService;

    @Autowired
    private OAuth2ClientService oAuth2ClientService;

    @Autowired
    private OtaPackageService otaPackageService;

    @Autowired
    private QueueService queueService;

    @Autowired
    private RateLimitService rateLimitService;

    @Autowired
    private RelationService relationService;

    @Autowired
    private ResourceService resourceService;

    @Autowired
    private RuleChainService ruleChainService;

    @Autowired
    private ScClusterService clusterService;

    @Autowired
    private TenantProfileService tenantProfileService;

    @Autowired
    private ScTenantProfileCache tenantProfileCache;

    @Autowired
    private TenantService tenantService;

    @Autowired
    private UserService userService;

    @Autowired
    private WidgetTypeService widgetTypeService;

    @Autowired
    private WidgetsBundleService widgetsBundleService;

    @Autowired
    private Optional<EdgeStatsCounterService> statsCounterService;

    // PE services
    @Autowired
    private CustomersHierarchyEdgeService customersHierarchyEdgeService;

    @Autowired
    private CustomMenuService customMenuService;

    @Autowired
    private CustomTranslationService customTranslationService;

    @Autowired
    private ConverterService converterService;

    @Autowired
    private DeviceGroupOtaPackageService deviceGroupOtaPackageService;

    @Autowired
    private EntityGroupService entityGroupService;

    @Autowired
    private GroupPermissionService groupPermissionService;

    @Autowired
    private IntegrationService integrationService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private SchedulerEventService schedulerEventService;

    @Autowired
    private ReportTemplateService reportTemplateService;

    // processors
    @Autowired
    private AlarmProcessor alarmProcessor;

    @Autowired
    private AlarmCommentProcessor alarmCommentProcessor;

    @Autowired
    private AssetEdgeProcessor assetProcessor;

    @Autowired
    private AssetProfileEdgeProcessor assetProfileProcessor;

    @Autowired
    private DashboardEdgeProcessor dashboardProcessor;

    @Autowired
    private DeviceEdgeProcessor deviceProcessor;

    @Autowired
    private DeviceProfileEdgeProcessor deviceProfileProcessor;

    @Autowired
    private DeviceOtaPackageEdgeProcessor deviceOtaPackageProcessor;

    @Autowired
    private EdgeEntityProcessor edgeEntityProcessor;

    @Autowired
    private EntityViewEdgeProcessor entityViewProcessor;

    @Autowired
    private NotificationRuleProcessor ruleProcessor;

    @Autowired
    private RelationEdgeProcessor relationProcessor;

    @Autowired
    private ResourceEdgeProcessor resourceProcessor;

    @Autowired
    private RuleChainEdgeProcessor ruleChainProcessor;

    @Autowired
    private RuleChainMetadataEdgeProcessor ruleChainMetadataProcessor;

    @Autowired
    private TelemetryEdgeProcessor telemetryProcessor;

    @Autowired
    private TenantEdgeProcessor tenantProcessor;

    @Autowired
    private TenantProfileEdgeProcessor tenantProfileProcessor;

    @Autowired
    private WidgetBundleEdgeProcessor widgetBundleProcessor;

    @Autowired
    private WidgetTypeEdgeProcessor widgetTypeProcessor;

    // PE processors
    @Autowired
    private ConverterEdgeProcessor converterProcessor;

    @Autowired
    private CustomMenuEdgeProcessor customMenuProcessor;

    @Autowired
    private CustomTranslationEdgeProcessor customTranslationProcessor;

    @Autowired
    private EntityGroupEdgeProcessor entityGroupProcessor;

    @Autowired
    private GroupPermissionsEdgeProcessor groupPermissionsProcessor;

    @Autowired
    private IntegrationEdgeProcessor integrationProcessor;

    @Autowired
    private RoleEdgeProcessor roleProcessor;

    @Autowired
    private SchedulerEventEdgeProcessor schedulerProcessor;

    @Autowired
    private WhiteLabelingEdgeProcessor whiteLabelingProcessor;

    @Autowired
    private ReportTemplateProcessor reportTemplateProcessor;

    @Autowired
    private SchedulerEventEdgeProcessor schedulerEventProcessor;

    // config
    @Autowired
    private EdgeEventStorageSettings edgeEventStorageSettings;

    // callback
    @Autowired
    private GrpcCallbackExecutorService grpcCallbackExecutorService;

    @Autowired
    private CalculatedFieldService calculatedFieldService;

    @Autowired
    private EncryptionService encryptionService;

    @Autowired
    private SecretService secretService;

    @Autowired
    private CalculatedFieldProcessor calculatedFieldProcessor;

    @Autowired
    private AiModelService aiModelService;

    @Autowired
    private AiModelProcessor aiModelProcessor;

    @Autowired
    private ApiKeyService apiKeyService;

    @Autowired
    private ApiKeyProcessor apiKeyProcessor;

    @Autowired
    private UserProcessor userProcessor;

    public EdgeProcessor getProcessor(EdgeEventType edgeEventType) {
        EdgeProcessor processor = processorMap.get(edgeEventType);
        if (processor == null) {
            throw new UnsupportedOperationException("No processor found for EdgeEventType: " + edgeEventType);
        }
        return processor;
    }

}
