// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.notification.rule.trigger;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmCommentType;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.alarm.AlarmStatusFilter;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.NameLabelAndCustomerDetails;
import com.sconnect.server.common.data.notification.info.AlarmCommentNotificationInfo;
import com.sconnect.server.common.data.notification.info.RuleOriginatedNotificationInfo;
import com.sconnect.server.common.data.notification.rule.trigger.AlarmCommentTrigger;
import com.sconnect.server.common.data.notification.rule.trigger.config.AlarmCommentNotificationRuleTriggerConfig;
import com.sconnect.server.common.data.notification.rule.trigger.config.NotificationRuleTriggerType;
import com.sconnect.server.dao.entity.EntityService;

import static org.apache.commons.collections4.CollectionUtils.isEmpty;
import static com.sconnect.server.common.data.util.CollectionsUtil.emptyOrContains;

@Service
@RequiredArgsConstructor
public class AlarmCommentTriggerProcessor implements NotificationRuleTriggerProcessor<AlarmCommentTrigger, AlarmCommentNotificationRuleTriggerConfig> {

    private final EntityService entityService;

    @Override
    public boolean matchesFilter(AlarmCommentTrigger trigger, AlarmCommentNotificationRuleTriggerConfig triggerConfig) {
        if (trigger.getActionType() == ActionType.UPDATED_COMMENT && !triggerConfig.isNotifyOnCommentUpdate()) {
            return false;
        }
        if (triggerConfig.isOnlyUserComments()) {
            if (trigger.getComment().getType() == AlarmCommentType.SYSTEM) {
                return false;
            }
        }
        Alarm alarm = trigger.getAlarm();
        return emptyOrContains(triggerConfig.getAlarmTypes(), alarm.getType()) &&
                emptyOrContains(triggerConfig.getAlarmSeverities(), alarm.getSeverity()) &&
                (isEmpty(triggerConfig.getAlarmStatuses()) || AlarmStatusFilter.from(triggerConfig.getAlarmStatuses()).matches(alarm));
    }

    @Override
    public RuleOriginatedNotificationInfo constructNotificationInfo(AlarmCommentTrigger trigger) {
        Alarm alarm = trigger.getAlarm();
        String originatorName, originatorLabel;
        if (alarm instanceof AlarmInfo) {
            originatorName = ((AlarmInfo) alarm).getOriginatorName();
            originatorLabel = ((AlarmInfo) alarm).getOriginatorLabel();
        } else {
            var infoOpt = entityService.fetchNameLabelAndCustomerDetails(trigger.getTenantId(), alarm.getOriginator());
            originatorName = infoOpt.map(NameLabelAndCustomerDetails::getName).orElse(null);
            originatorLabel = infoOpt.map(NameLabelAndCustomerDetails::getLabel).orElse(null);
        }
        return AlarmCommentNotificationInfo.builder()
                .comment(trigger.getComment().getComment().get("text").asText())
                .action(trigger.getActionType() == ActionType.ADDED_COMMENT ? "added" : "updated")
                .userEmail(trigger.getUser().getEmail())
                .userFirstName(trigger.getUser().getFirstName())
                .userLastName(trigger.getUser().getLastName())
                .alarmId(alarm.getUuidId())
                .alarmType(alarm.getType())
                .alarmOriginator(alarm.getOriginator())
                .alarmOriginatorName(originatorName)
                .alarmOriginatorLabel(originatorLabel)
                .alarmSeverity(alarm.getSeverity())
                .alarmStatus(alarm.getStatus())
                .alarmCustomerId(alarm.getCustomerId())
                .dashboardId(alarm.getDashboardId())
                .build();
    }

    @Override
    public NotificationRuleTriggerType getTriggerType() {
        return NotificationRuleTriggerType.ALARM_COMMENT;
    }

}
