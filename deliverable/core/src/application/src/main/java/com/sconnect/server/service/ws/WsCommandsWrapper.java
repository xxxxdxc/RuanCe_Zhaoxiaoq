// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.ws;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.service.ws.log.cmd.LogsSubscriptionCmd;
import com.sconnect.server.service.ws.log.cmd.LogsUnsubscribeCmd;
import com.sconnect.server.service.ws.notification.cmd.MarkAllNotificationsAsReadCmd;
import com.sconnect.server.service.ws.notification.cmd.MarkNotificationsAsReadCmd;
import com.sconnect.server.service.ws.notification.cmd.NotificationsCountSubCmd;
import com.sconnect.server.service.ws.notification.cmd.NotificationsSubCmd;
import com.sconnect.server.service.ws.notification.cmd.NotificationsUnsubCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v1.AttributesSubscriptionCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v1.GetHistoryCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v1.TimeseriesSubscriptionCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmCountCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmCountUnsubscribeCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmDataCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmDataUnsubscribeCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmStatusCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.EntityCountCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.EntityCountUnsubscribeCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.EntityDataCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.EntityDataUnsubscribeCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmStatusUnsubscribeCmd;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class WsCommandsWrapper {

    private AuthCmd authCmd;

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
            @Type(name = "ATTRIBUTES", value = AttributesSubscriptionCmd.class),
            @Type(name = "TIMESERIES", value = TimeseriesSubscriptionCmd.class),
            @Type(name = "TIMESERIES_HISTORY", value = GetHistoryCmd.class),
            @Type(name = "ENTITY_DATA", value = EntityDataCmd.class),
            @Type(name = "ENTITY_COUNT", value = EntityCountCmd.class),
            @Type(name = "ALARM_DATA", value = AlarmDataCmd.class),
            @Type(name = "ALARM_COUNT", value = AlarmCountCmd.class),
            @Type(name = "ALARM_STATUS", value = AlarmStatusCmd.class),
            @Type(name = "NOTIFICATIONS", value = NotificationsSubCmd.class),
            @Type(name = "NOTIFICATIONS_COUNT", value = NotificationsCountSubCmd.class),
            @Type(name = "MARK_NOTIFICATIONS_AS_READ", value = MarkNotificationsAsReadCmd.class),
            @Type(name = "MARK_ALL_NOTIFICATIONS_AS_READ", value = MarkAllNotificationsAsReadCmd.class),
            @Type(name = "ALARM_DATA_UNSUBSCRIBE", value = AlarmDataUnsubscribeCmd.class),
            @Type(name = "ALARM_COUNT_UNSUBSCRIBE", value = AlarmCountUnsubscribeCmd.class),
            @Type(name = "ENTITY_DATA_UNSUBSCRIBE", value = EntityDataUnsubscribeCmd.class),
            @Type(name = "ENTITY_COUNT_UNSUBSCRIBE", value = EntityCountUnsubscribeCmd.class),
            @Type(name = "NOTIFICATIONS_UNSUBSCRIBE", value = NotificationsUnsubCmd.class),
            @Type(name = "ALARM_STATUS_UNSUBSCRIBE", value = AlarmStatusUnsubscribeCmd.class),
            @Type(name = "LOGS", value = LogsSubscriptionCmd.class),
            @Type(name = "LOGS_UNSUBSCRIBE", value = LogsUnsubscribeCmd.class),
    })
    private List<WsCmd> cmds;

}
