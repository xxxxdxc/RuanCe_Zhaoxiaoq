// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.subscription;

import lombok.Builder;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.log.sub.LogsSubscriptionUpdate;

import java.util.function.BiConsumer;

public class ScLogsSubscription extends ScSubscription<LogsSubscriptionUpdate> {

    @Builder
    public ScLogsSubscription(String serviceId, String sessionId, int subscriptionId, TenantId tenantId, EntityId entityId,
                              BiConsumer<ScSubscription<LogsSubscriptionUpdate>, LogsSubscriptionUpdate> updateProcessor) {
        super(serviceId, sessionId, subscriptionId, tenantId, entityId, ScSubscriptionType.LOGS, updateProcessor);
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
