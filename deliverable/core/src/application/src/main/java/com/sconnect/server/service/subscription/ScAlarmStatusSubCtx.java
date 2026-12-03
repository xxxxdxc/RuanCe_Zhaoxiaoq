// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.subscription;

import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.query.OriginatorAlarmFilter;
import com.sconnect.server.dao.alarm.AlarmService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.ws.WebSocketService;
import com.sconnect.server.service.ws.WebSocketSessionRef;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmStatusCmd;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmStatusUpdate;
import com.sconnect.server.service.ws.telemetry.sub.AlarmSubscriptionUpdate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@ToString(callSuper = true)
public class ScAlarmStatusSubCtx extends ScAbstractSubCtx {

    private final AlarmService alarmService;
    private final int alarmsPerAlarmStatusSubscriptionCacheSize;

    private volatile ScAlarmStatusSubscription subscription;

    public ScAlarmStatusSubCtx(String serviceId, WebSocketService wsService,
                               ScLocalSubscriptionService localSubscriptionService,
                               SubscriptionServiceStatistics stats, AlarmService alarmService,
                               int alarmsPerAlarmStatusSubscriptionCacheSize,
                               WebSocketSessionRef sessionRef, int cmdId) {
        super(serviceId, wsService, localSubscriptionService, stats, sessionRef, cmdId);
        this.alarmService = alarmService;
        this.alarmsPerAlarmStatusSubscriptionCacheSize = alarmsPerAlarmStatusSubscriptionCacheSize;
    }

    @Override
    public boolean isDynamic() {
        return false;
    }

    @Override
    public void stop() {
        super.stop();
        localSubscriptionService.cancelSubscription(getTenantId(), sessionRef.getSessionId(), subscription.getSubscriptionId());
    }

    public void createSubscription(AlarmStatusCmd cmd) {
        SecurityUser securityCtx = sessionRef.getSecurityCtx();
        subscription = ScAlarmStatusSubscription.builder()
                .serviceId(serviceId)
                .sessionId(sessionRef.getSessionId())
                .subscriptionId(sessionRef.getSessionSubIdSeq().incrementAndGet())
                .tenantId(securityCtx.getTenantId())
                .entityId(cmd.getOriginatorId())
                .typeList(cmd.getTypeList())
                .severityList(cmd.getSeverityList())
                .updateProcessor(this::handleAlarmStatusSubscriptionUpdate)
                .build();
        localSubscriptionService.addSubscription(subscription, sessionRef);
    }

    public void sendUpdate() {
        sendWsMsg(AlarmStatusUpdate.builder()
                .cmdId(cmdId)
                .active(subscription.hasAlarms())
                .build());
    }

    public void fetchActiveAlarms() {
        log.trace("[{}, subId: {}] Fetching active alarms from DB", subscription.getSessionId(), subscription.getSubscriptionId());
        OriginatorAlarmFilter originatorAlarmFilter = new OriginatorAlarmFilter(subscription.getEntityId(), subscription.getTypeList(), subscription.getSeverityList());
        List<UUID> alarmIds = alarmService.findActiveOriginatorAlarms(subscription.getTenantId(), originatorAlarmFilter, alarmsPerAlarmStatusSubscriptionCacheSize);

        subscription.getAlarmIds().addAll(alarmIds);
        subscription.setHasMoreAlarmsInDB(alarmIds.size() == alarmsPerAlarmStatusSubscriptionCacheSize);
    }

    private void handleAlarmStatusSubscriptionUpdate(ScSubscription<AlarmSubscriptionUpdate> sub, AlarmSubscriptionUpdate subscriptionUpdate) {
        try {
            AlarmInfo alarm = subscriptionUpdate.getAlarm();
            if (!alarm.getOriginator().equals(subscription.getEntityId())) {
                return;
            }
            Set<UUID> alarmsIds = subscription.getAlarmIds();
            if (alarmsIds.contains(alarm.getId().getId())) {
                if (!subscription.matches(alarm) || subscriptionUpdate.isAlarmDeleted()) {
                    alarmsIds.remove(alarm.getId().getId());
                    if (alarmsIds.isEmpty()) {
                        if (subscription.isHasMoreAlarmsInDB()) {
                            fetchActiveAlarms();
                            if (alarmsIds.isEmpty()) {
                                sendUpdate();
                            }
                        } else {
                            sendUpdate();
                        }
                    }
                }
            } else if (subscription.matches(alarm)) {
                if (alarmsIds.size() < alarmsPerAlarmStatusSubscriptionCacheSize) {
                    alarmsIds.add(alarm.getId().getId());
                    if (alarmsIds.size() == 1) {
                        sendUpdate();
                    }
                } else {
                    subscription.setHasMoreAlarmsInDB(true);
                }
            }
        } catch (Exception e) {
            log.error("[{}, subId: {}] Failed to handle update for alarm status subscription: {}", subscription.getSessionId(), subscription.getSubscriptionId(), subscriptionUpdate, e);
        }
    }
}
