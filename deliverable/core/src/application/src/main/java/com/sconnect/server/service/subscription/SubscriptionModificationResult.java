// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.subscription;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

/**
 * The modification result of entity subscription
 */
@Builder
@Data
public class SubscriptionModificationResult {

    private TenantId tenantId;
    private EntityId entityId;
    private ScSubscription<?> subscription;
    private ScSubscription<?> missedUpdatesCandidate;
    private ScEntitySubEvent event;

    public boolean hasEvent() {
        return event != null;
    }
}
