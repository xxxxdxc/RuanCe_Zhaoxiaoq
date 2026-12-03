// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.subscription;

import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.discovery.event.ClusterTopologyChangeEvent;
import com.sconnect.server.service.ws.WebSocketSessionRef;
import com.sconnect.server.service.log.sub.LogsSubscriptionUpdate;
import com.sconnect.server.service.ws.notification.sub.NotificationRequestUpdate;
import com.sconnect.server.service.ws.notification.sub.NotificationsSubscriptionUpdate;

import java.util.List;

public interface ScLocalSubscriptionService {

    void addSubscription(ScSubscription<?> subscription, WebSocketSessionRef sessionRef);

    void onSubEventCallback(TransportProtos.ScEntitySubEventCallbackProto subEventCallback, ScCallback callback);

    void onSubEventCallback(TenantId tenantId, EntityId entityId, int seqNumber, ScEntityUpdatesInfo entityUpdatesInfo, ScCallback empty);

    void cancelSubscription(TenantId tenantId, String sessionId, int subscriptionId);

    void cancelAllSessionSubscriptions(TenantId tenantId, String sessionId);

    void onTimeSeriesUpdate(TransportProtos.ScSubUpdateProto tsUpdate, ScCallback callback);

    void onTimeSeriesUpdate(EntityId entityId, List<TsKvEntry> update, ScCallback callback);

    void onAttributesUpdate(TransportProtos.ScSubUpdateProto attrUpdate, ScCallback callback);

    void onAttributesUpdate(EntityId entityId, String scope, List<TsKvEntry> update, ScCallback callback);

    void onAlarmUpdate(EntityId entityId, AlarmInfo alarm, boolean deleted, ScCallback callback);

    void onAlarmUpdate(TransportProtos.ScAlarmSubUpdateProto update, ScCallback callback);

    void onNotificationUpdate(EntityId entityId, NotificationsSubscriptionUpdate subscriptionUpdate, ScCallback callback);

    void onLogsUpdate(EntityId entityId, LogsSubscriptionUpdate update, ScCallback callback);

    void onApplicationEvent(ClusterTopologyChangeEvent event);

    void onCoreStartupMsg(TransportProtos.CoreStartupMsg coreStartupMsg);

    void onNotificationRequestUpdate(TenantId tenantId, NotificationRequestUpdate update, ScCallback callback);

    void onNotificationUpdate(TransportProtos.NotificationsSubUpdateProto notificationsUpdate, ScCallback callback);

}
