// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.notification.channels;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.sconnect.rule.engine.api.notification.SlackService;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.NotificationDeliveryMethod;
import com.sconnect.server.common.data.notification.NotificationRequestConfig;
import com.sconnect.server.common.data.notification.settings.NotificationSettings;
import com.sconnect.server.common.data.notification.settings.SlackNotificationDeliveryMethodConfig;
import com.sconnect.server.common.data.notification.targets.slack.SlackConversation;
import com.sconnect.server.common.data.notification.targets.slack.SlackFile;
import com.sconnect.server.common.data.notification.template.SlackDeliveryMethodNotificationTemplate;
import com.sconnect.server.common.data.report.ReportData;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.dao.notification.NotificationSettingsService;
import com.sconnect.server.dao.report.ReportService;
import com.sconnect.server.service.notification.NotificationProcessingContext;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SlackNotificationChannel implements NotificationChannel<SlackConversation, SlackDeliveryMethodNotificationTemplate> {

    private final SlackService slackService;
    private final NotificationSettingsService notificationSettingsService;
    private final ReportService reportService;

    @Override
    public void sendNotification(SlackConversation conversation, SlackDeliveryMethodNotificationTemplate processedTemplate, NotificationProcessingContext ctx) throws Exception {
        SlackNotificationDeliveryMethodConfig config = ctx.getDeliveryMethodConfig(NotificationDeliveryMethod.SLACK);
        List<SlackFile> files = null;
        NotificationRequestConfig requestConfig = ctx.getRequest().getAdditionalConfig();
        if (requestConfig != null && CollectionsUtil.isNotEmpty(requestConfig.getReports())) {
            files = requestConfig.getReports().stream()
                    .map(reportId -> {
                        ReportData reportData = reportService.getReportDataById(ctx.getTenantId(), reportId);
                        return SlackFile.builder()
                                .name(reportData.getName())
                                .data(reportData.getData())
                                .build();
                    })
                    .toList();
        }
        slackService.sendMessage(ctx.getTenantId(), config.getBotToken(), conversation.getId(), processedTemplate.getBody(), files);
    }

    @Override
    public void check(TenantId tenantId) throws Exception {
        NotificationSettings notificationSettings = notificationSettingsService.findNotificationSettings(tenantId);
        if (!notificationSettings.getDeliveryMethodsConfigs().containsKey(NotificationDeliveryMethod.SLACK)) {
            throw new RuntimeException("Slack API token is not configured");
        }
    }

    @Override
    public NotificationDeliveryMethod getDeliveryMethod() {
        return NotificationDeliveryMethod.SLACK;
    }

}
