// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.subscription;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.log.LogStreamDispatcher;

public class ScAgentUnitRemoteSubsInfo extends ScEntityRemoteSubsInfo {

    public ScAgentUnitRemoteSubsInfo(TenantId tenantId, EntityId entityId) {
        super(tenantId, entityId);
    }

    @Override
    public ScEntitySubsUpdateInfo updateAndCheckIsEmpty(String serviceId, ScEntitySubEvent event) {
        boolean isEmptyLogSubsBeforeEvent = !coversLogs();
        ScEntitySubsUpdateInfo generalUpdInfo = super.updateAndCheckIsEmpty(serviceId, event);
        boolean isEmptyLogSubsAfterEvent = !coversLogs();

        return new ScAgentUnitSubsUpdateInfo(generalUpdInfo.isDuplicate(), generalUpdInfo.isEmpty(),
                isEmptyLogSubsBeforeEvent, isEmptyLogSubsAfterEvent);
    }

    @Override
    public ScEntitySubsUpdateInfo removeAndGetUpdateInfo(String serviceId) {
        boolean isEmptyLogSubsBeforeEvent = !coversLogs();
        ScEntitySubsUpdateInfo generalUpdInfo = super.removeAndGetUpdateInfo(serviceId);
        if (generalUpdInfo == null) {
            return null;
        }
        return new ScAgentUnitSubsUpdateInfo(false, generalUpdInfo.isEmpty(),
                isEmptyLogSubsBeforeEvent, !coversLogs());
    }

    public boolean coversLogs() {
        return getSubs().values().stream().anyMatch(ScSubscriptionsInfo::isLogs);
    }

    @Data
    @NoArgsConstructor
    @EqualsAndHashCode(callSuper = true)
    public static final class ScAgentUnitSubsUpdateInfo extends ScEntitySubsUpdateInfo {

        private boolean emptyLogSubsBeforeEvent;
        private boolean emptyLogSubsAfterEvent;

        public ScAgentUnitSubsUpdateInfo(boolean isDuplicate, boolean isEmpty,
                                         boolean emptyLogSubsBeforeEvent, boolean emptyLogSubsAfterEvent) {
            super(isDuplicate, isEmpty);
            this.emptyLogSubsBeforeEvent = emptyLogSubsBeforeEvent;
            this.emptyLogSubsAfterEvent = emptyLogSubsAfterEvent;
        }
    }
}
