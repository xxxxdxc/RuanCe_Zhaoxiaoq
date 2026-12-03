// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc;

import com.google.common.util.concurrent.FutureCallback;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.rule.engine.api.AttributesSaveRequest;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.BooleanDataEntry;
import com.sconnect.server.common.data.kv.LongDataEntry;
import com.sconnect.server.service.cloud.info.EdgeInfoHolder;
import com.sconnect.server.service.state.DefaultDeviceStateService;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

@Service
@Slf4j
@RequiredArgsConstructor
public class ConnectionStatusManager {

    private final TelemetrySubscriptionService tsSubService;
    private final EdgeInfoHolder edgeInfoHolder;

    public void updateConnectivityStatus(boolean activityState) {
        TenantId tenantId = edgeInfoHolder.getTenantId();

        if (tenantId != null) {
            save(tenantId, DefaultDeviceStateService.ACTIVITY_STATE, activityState);
            if (activityState) {
                save(tenantId, DefaultDeviceStateService.LAST_CONNECT_TIME, System.currentTimeMillis());
            } else {
                save(tenantId, DefaultDeviceStateService.LAST_DISCONNECT_TIME, System.currentTimeMillis());
            }
        }
    }

    private void save(TenantId tenantId, String key, long value) {
        tsSubService.saveAttributes(AttributesSaveRequest.builder()
                .tenantId(TenantId.SYS_TENANT_ID)
                .entityId(tenantId)
                .scope(AttributeScope.SERVER_SCOPE)
                .entry(new LongDataEntry(key, value))
                .notifyDevice(true)
                .callback(new AttributeSaveCallback(key, value))
                .build());
    }

    private void save(TenantId tenantId, String key, boolean value) {
        tsSubService.saveAttributes(AttributesSaveRequest.builder()
                .tenantId(TenantId.SYS_TENANT_ID)
                .entityId(tenantId)
                .scope(AttributeScope.SERVER_SCOPE)
                .entry(new BooleanDataEntry(key, value))
                .notifyDevice(true)
                .callback(new AttributeSaveCallback(key, value))
                .build());
    }

    private record AttributeSaveCallback(String key, Object value) implements FutureCallback<Void> {

        @Override
        public void onSuccess(Void result) {
            log.trace("Successfully updated attribute [{}] with value [{}]", key, value);
        }

        @Override
        public void onFailure(Throwable t) {
            log.warn("Failed to update attribute [{}] with value [{}]", key, value, t);
        }

    }
}
