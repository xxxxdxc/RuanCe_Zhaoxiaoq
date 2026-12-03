// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.cloud.CloudEventService;
import com.sconnect.server.dao.cloud.EdgeSettingsService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.cloud.rpc.CloudEventStorageSettings;
import com.sconnect.server.service.cloud.rpc.processor.AdminSettingsCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.AiModelCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.AlarmCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.AlarmCommentCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.ApiKeyCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.AssetCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.AssetProfileCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.CalculatedFieldCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.ConverterCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.CustomMenuCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.CustomTranslationCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.CustomerCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.DashboardCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.DeviceCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.DeviceProfileCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.EdgeCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.EncryptionKeyCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.EntityGroupCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.EntityViewCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.GroupPermissionCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.IntegrationCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.MailCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.NotificationCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.OAuth2CloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.OtaPackageCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.QueueCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.RelationCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.ReportTemplateCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.ResourceCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.RoleCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.RuleChainCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.SchedulerEventCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.SecretCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.SendNotificationCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.SmsCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.TelemetryCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.TenantCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.TenantProfileCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.UserCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.WhiteLabelingCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.WidgetBundleCloudProcessor;
import com.sconnect.server.service.cloud.rpc.processor.WidgetTypeCloudProcessor;
import com.sconnect.server.service.edge.rpc.processor.EdgeProcessor;
import com.sconnect.server.service.executors.DbCallbackExecutorService;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Lazy
@Data
@Slf4j
@Component
@ScCoreComponent
public class CloudContextComponent {

    private Map<CloudEventType, EdgeProcessor> processorMap = new EnumMap<>(CloudEventType.class);

    @Autowired
    public CloudContextComponent(List<EdgeProcessor> processors) {
        processors.forEach(processor -> {
            CloudEventType eventType = processor.getCloudEventType();
            if (eventType != null) {
                processorMap.put(eventType, processor);
            }
        });
    }

    // services
    @Autowired
    private AttributesService attributesService;

    @Autowired
    private CloudEventService cloudEventService;

    // processors
    @Autowired
    private AdminSettingsCloudProcessor adminSettingsProcessor;

    @Autowired
    private AlarmCommentCloudProcessor alarmCommentProcessor;

    @Autowired
    private AlarmCloudProcessor alarmProcessor;

    @Autowired
    private AssetCloudProcessor assetProcessor;

    @Autowired
    private AssetProfileCloudProcessor assetProfileProcessor;

    @Autowired
    private CustomerCloudProcessor customerProcessor;

    @Autowired
    private DashboardCloudProcessor dashboardProcessor;

    @Autowired
    private DeviceCloudProcessor deviceProcessor;

    @Autowired
    private DeviceProfileCloudProcessor deviceProfileProcessor;

    @Autowired
    private EdgeCloudProcessor edgeProcessor;

    @Autowired
    private EntityViewCloudProcessor entityViewProcessor;

    @Autowired
    private NotificationCloudProcessor notificationProcessor;

    @Autowired
    private OAuth2CloudProcessor oAuth2Processor;

    @Autowired
    private OtaPackageCloudProcessor otaPackageProcessor;

    @Autowired
    private QueueCloudProcessor queueProcessor;

    @Autowired
    private RelationCloudProcessor relationProcessor;

    @Autowired
    private ResourceCloudProcessor resourceProcessor;

    @Autowired
    private RuleChainCloudProcessor ruleChainProcessor;

    @Autowired
    private TelemetryCloudProcessor telemetryProcessor;

    @Autowired
    private TenantCloudProcessor tenantProcessor;

    @Autowired
    private TenantProfileCloudProcessor tenantProfileProcessor;

    @Autowired
    private UserCloudProcessor userProcessor;

    @Autowired
    private WidgetBundleCloudProcessor widgetsBundleProcessor;

    @Autowired
    private WidgetTypeCloudProcessor widgetTypeProcessor;

    @Autowired
    private AiModelCloudProcessor aiModelProcessor;

    @Autowired
    private EntityGroupCloudProcessor entityGroupProcessor;

    @Autowired
    private SchedulerEventCloudProcessor schedulerEventProcessor;

    @Autowired
    private RoleCloudProcessor roleProcessor;

    @Autowired
    private GroupPermissionCloudProcessor groupPermissionProcessor;

    @Autowired
    private CustomTranslationCloudProcessor customTranslationProcessor;

    @Autowired
    private CustomMenuCloudProcessor customMenuProcessor;

    @Autowired
    private WhiteLabelingCloudProcessor whiteLabelingProcessor;

    @Autowired
    private ConverterCloudProcessor converterProcessor;

    @Autowired
    private IntegrationCloudProcessor integrationProcessor;

    @Autowired
    private ResourceCloudProcessor scResourceProcessor;

    @Autowired
    private ReportTemplateCloudProcessor reportTemplateProcessor;

    @Autowired
    private SecretCloudProcessor secretProcessor;

    @Autowired
    private EncryptionKeyCloudProcessor encryptionKeyCloudProcessor;

    // config
    @Autowired
    private EdgeSettingsService edgeSettingsService;

    @Autowired
    private CloudEventStorageSettings cloudEventStorageSettings;

    @Autowired
    private ApiKeyCloudProcessor apiKeyCloudProcessor;

    @Autowired
    private CalculatedFieldCloudProcessor calculatedFieldProcessor;

    @Autowired
    private MailCloudProcessor mailProcessor;

    @Autowired
    private SmsCloudProcessor smsProcessor;

    @Autowired
    private SendNotificationCloudProcessor sendNotificationProcessor;

    // callback
    @Autowired
    private DbCallbackExecutorService dbCallbackExecutorService;

    public EdgeProcessor getProcessor(CloudEventType cloudEventType) {
        EdgeProcessor processor = processorMap.get(cloudEventType);
        if (processor == null) {
            throw new UnsupportedOperationException("No processor found for CloudEventType: " + cloudEventType);
        }
        return processor;
    }

}
