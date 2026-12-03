// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.subscription;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.subscription.ScEntityRemoteSubsInfo.ScEntitySubsUpdateInfo;

import java.util.function.Supplier;

public interface SubEventObserver {

    EntityType entityType();

    void onSubEvent(ScEntitySubEvent event, ScEntitySubsUpdateInfo entityUpdateInfo,
                    Supplier<ScEntityRemoteSubsInfo> committedSubsInfo);

    void onSubsRemoved(TenantId tenantId, EntityId entityId, ScEntitySubsUpdateInfo entityUpdateInfo,
                       Supplier<ScEntityRemoteSubsInfo> committedSubsInfo);

    default ScEntityRemoteSubsInfo createSubsInfo(TenantId tenantId, EntityId entityId) {
        return new ScEntityRemoteSubsInfo(tenantId, entityId);
    }

}
