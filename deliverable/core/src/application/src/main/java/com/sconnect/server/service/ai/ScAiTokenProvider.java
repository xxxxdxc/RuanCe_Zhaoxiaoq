// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.Map;

public interface ScAiTokenProvider {

    String getToken(SecurityUser user);

    default Map<String, String> getAdditionalInfo(SecurityUser user) {
        return Map.of();
    }

    default boolean isTokenAvailable() {
        return true;
    }

    String getToken(TenantId tenantId, UserId userId);

    default Map<String, String> getAdditionalInfo(TenantId tenantId, UserId userId) {
        return Map.of();
    }

}
