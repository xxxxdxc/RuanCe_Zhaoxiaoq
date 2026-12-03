// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.subscription;

import lombok.Builder;
import lombok.Getter;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.ws.telemetry.sub.AlarmSubscriptionUpdate;

import java.util.function.BiConsumer;

public class ScAlarmsSubscription extends ScSubscription<AlarmSubscriptionUpdate> {

    @Getter
    private final long ts;

    @Builder
    public ScAlarmsSubscription(String serviceId, String sessionId, int subscriptionId, TenantId tenantId, EntityId entityId,
                                BiConsumer<ScSubscription<AlarmSubscriptionUpdate>, AlarmSubscriptionUpdate> updateProcessor, long ts) {
        super(serviceId, sessionId, subscriptionId, tenantId, entityId, ScSubscriptionType.ALARMS, updateProcessor);
        this.ts = ts;
    }

    @Override
    public boolean equals(Object o) {
        return super.equals(o);
    }

    @Override
    public int hashCode() {
        return super.hashCode();
    }
}
