// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import org.thingsboard.ai.common.client.TbAiHeaders;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.exception.SconnectRuntimeException;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.install.ProjectInfo;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

// The handshake carries no Origin: the origin SConnect AI uses comes from the channel's hello and start frames.
@Component
@ScCoreComponent
@RequiredArgsConstructor
@ConditionalOnExpression("'${ai.jwt.signing_key:}' == ''")
class OnPremiseScAiTokenProvider implements ScAiTokenProvider {

    private final ProjectInfo projectInfo;

    @Override
    public String getToken(SecurityUser user) {
        return requireAiToken(() -> new SconnectRuntimeException("AI is not available for the current subscription plan", SconnectErrorCode.PERMISSION_DENIED));
    }

    @Override
    public Map<String, String> getAdditionalInfo(SecurityUser user) {
        return additionalInfo(user.getUuidId(), user.getTenantId());
    }

    @Override
    public boolean isTokenAvailable() {
        return false;
    }

    @Override
    public String getToken(TenantId tenantId, UserId userId) {
        return requireAiToken(() -> new IllegalStateException("AI token is not available"));
    }

    @Override
    public Map<String, String> getAdditionalInfo(TenantId tenantId, UserId userId) {
        return additionalInfo(userId.getId(), tenantId);
    }

    private String requireAiToken(Supplier<RuntimeException> onMissingToken) {
        throw onMissingToken.get();
    }

    private Map<String, String> additionalInfo(UUID userId, TenantId tenantId) {
        return Map.of(
                TbAiHeaders.USER_ID, userId.toString(),
                TbAiHeaders.TENANT_ID, tenantId.getId().toString(),
                TbAiHeaders.TB_VERSION, projectInfo.getProjectVersion()
        );
    }

}
