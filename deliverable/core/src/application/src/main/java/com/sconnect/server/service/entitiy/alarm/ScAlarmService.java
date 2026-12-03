// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.alarm;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmInfo;
import com.sconnect.server.common.data.alarm.AlarmRef;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;

import java.util.List;
import java.util.UUID;

public interface ScAlarmService {

    Alarm save(Alarm entity, User user) throws SconnectException;

    AlarmInfo ack(Alarm alarm, User user) throws SconnectException;

    AlarmInfo ack(Alarm alarm, long ackTs, User user) throws SconnectException;

    AlarmInfo clear(Alarm alarm, User user) throws SconnectException;

    AlarmInfo clear(Alarm alarm, long clearTs, User user) throws SconnectException;

    AlarmInfo assign(Alarm alarm, UserId assigneeId, long assignTs, User user) throws SconnectException;

    AlarmInfo unassign(Alarm alarm, long unassignTs, User user) throws SconnectException;

    void unassignDeletedUserAlarms(TenantId tenantId, UserId userId, String userTitle, List<AlarmRef> alarmRefs, long unassignTs);

    // Backward-compatible fallback for in-flight tasks that carry only alarm ids (no originator): the originator is
    // resolved per alarm before routing the unassign. For backward compatibility with pre-4.3.1.4 tasks only.
    @Deprecated(since = "4.3.1.4", forRemoval = true)
    void unassignDeletedUserAlarmsByIds(TenantId tenantId, UserId userId, String userTitle, List<UUID> alarmIds, long unassignTs);

    boolean delete(Alarm alarm, User user);

}
