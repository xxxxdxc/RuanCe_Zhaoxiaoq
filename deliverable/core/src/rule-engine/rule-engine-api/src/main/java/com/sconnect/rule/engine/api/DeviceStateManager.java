// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api;

import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ScCallback;

public interface DeviceStateManager {

    void onDeviceConnect(TenantId tenantId, DeviceId deviceId, long connectTime, ScCallback callback);

    void onDeviceActivity(TenantId tenantId, DeviceId deviceId, long activityTime, ScCallback callback);

    void onDeviceDisconnect(TenantId tenantId, DeviceId deviceId, long disconnectTime, ScCallback callback);

    void onDeviceInactivity(TenantId tenantId, DeviceId deviceId, long inactivityTime, ScCallback callback);

    void onDeviceInactivityTimeoutUpdate(TenantId tenantId, DeviceId deviceId, long inactivityTimeout, ScCallback callback);

}
