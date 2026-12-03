// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.transport;

import org.thingsboard.ai.common.client.TbAiClient;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.service.security.model.SecurityUser;

/**
 * Everything one SConnect AI call needs on the SConnect side. {@code user} is null for background work (housekeeper deletions);
 * {@code scAccessToken} is null for calls during which SConnect AI never calls SConnect back. {@code clientOrigin} is the
 * SConnect base URL the user reached for this call: SConnect AI shows it to the user (device connectivity commands) and
 * audits it, and the calls back into SConnect are forwarded as if made through it.
 */
public record ScAiTurnContext(
        TenantId tenantId,
        UserId userId,
        SecurityUser user,
        String scAccessToken,
        String acceptLanguage,
        TbAiClient.TokenProvider tokenProvider,
        String clientOrigin
) {

    public ScAiTurnContext(SecurityUser user, String scAccessToken, String acceptLanguage,
                           TbAiClient.TokenProvider tokenProvider, String clientOrigin) {
        this(user.getTenantId(), user.getId(), user, scAccessToken, acceptLanguage, tokenProvider, clientOrigin);
    }

    public static ScAiTurnContext background(TenantId tenantId, UserId userId, TbAiClient.TokenProvider tokenProvider,
                                             String clientOrigin) {
        return new ScAiTurnContext(tenantId, userId, null, null, null, tokenProvider, clientOrigin);
    }

    public boolean isBackground() {
        return user == null;
    }

}
