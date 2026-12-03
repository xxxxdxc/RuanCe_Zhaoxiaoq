// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai;

import org.thingsboard.ai.common.client.TbAiClient;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.Map;

public final class ScAiTokenProviderFactory {

    private ScAiTokenProviderFactory() {}

    public static TbAiClient.TokenProvider userScoped(ScAiTokenProvider tokenProvider, SecurityUser user) {
        return new UserScopedTokenProvider(tokenProvider, user);
    }

    public static TbAiClient.TokenProvider idScoped(ScAiTokenProvider tokenProvider, TenantId tenantId, UserId userId) {
        return new IdScopedTokenProvider(tokenProvider, tenantId, userId);
    }

    private record UserScopedTokenProvider(ScAiTokenProvider tokenProvider, SecurityUser user) implements TbAiClient.TokenProvider {

        @Override
        public String getToken() {
            return tokenProvider.getToken(user);
        }

        @Override
        public Map<String, String> getAdditionalInfo() {
            return tokenProvider.getAdditionalInfo(user);
        }

    }

    private record IdScopedTokenProvider(ScAiTokenProvider tokenProvider, TenantId tenantId, UserId userId) implements TbAiClient.TokenProvider {

        @Override
        public String getToken() {
            return tokenProvider.getToken(tenantId, userId);
        }

        @Override
        public Map<String, String> getAdditionalInfo() {
            return tokenProvider.getAdditionalInfo(tenantId, userId);
        }

    }

}
