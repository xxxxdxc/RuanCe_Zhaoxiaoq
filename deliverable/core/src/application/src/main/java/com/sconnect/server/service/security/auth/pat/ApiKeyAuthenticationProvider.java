// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.security.auth.pat;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.pat.ApiKey;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.pat.ApiKeyService;
import com.sconnect.server.service.security.auth.AbstractAuthenticationProvider;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.model.token.ApiKeyAuthRequest;
import com.sconnect.server.service.security.permission.UserPermissionsService;
import com.sconnect.server.service.user.cache.UserAuthDetailsCache;

@Component
public class ApiKeyAuthenticationProvider extends AbstractAuthenticationProvider {

    private final ApiKeyService apiKeyService;

    public ApiKeyAuthenticationProvider(ApiKeyService apiKeyService, UserAuthDetailsCache userAuthDetailsCache,
                                        UserPermissionsService userPermissionsService, CustomerService customerService) {
        super(customerService, userAuthDetailsCache, userPermissionsService);
        this.apiKeyService = apiKeyService;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        ApiKeyAuthRequest apiKeyAuthRequest = (ApiKeyAuthRequest) authentication.getCredentials();
        SecurityUser securityUser = authenticate(apiKeyAuthRequest.apiKey(), apiKeyAuthRequest.userId(), apiKeyAuthRequest.customerId());
        return new ApiKeyAuthenticationToken(securityUser);
    }

    public SecurityUser authenticate(String key) {
        return authenticate(key, null, null);
    }

    private SecurityUser authenticate(String key, UserId userIdInternal, CustomerId customerIdInternal) {
        if (StringUtils.isEmpty(key)) {
            throw new BadCredentialsException("Empty API key");
        }
        ApiKey apiKey = apiKeyService.findApiKeyByValue(key);
        if (apiKey == null) {
            throw new BadCredentialsException("User not found for the provided API key");
        }
        if (!apiKey.isEnabled()) {
            throw new DisabledException("API key auth is not active");
        }
        if (apiKey.getExpirationTime() != 0 && apiKey.getExpirationTime() < System.currentTimeMillis()) {
            throw new CredentialsExpiredException("API key is expired");
        }

        ResolvedUser resolvedUser = resolveUser(apiKey, userIdInternal, customerIdInternal);

        SecurityUser securityUser;

        if (resolvedUser.isPublicCustomer()) {
            securityUser = super.authenticateByPublicId(resolvedUser.customerId().toString(), "Internal API key", null);
        } else {
            securityUser = authenticateByUserId(resolvedUser.tenantId(), resolvedUser.userId(), apiKey.isInternal() ? apiKey.getPermissions() : null, apiKey.isInternal());
        }

        return securityUser;
    }

    private ResolvedUser resolveUser(ApiKey apiKey, UserId userIdInternal, CustomerId customerIdInternal) {
        if (apiKey.isInternal()) {
            if (userIdInternal != null && !userIdInternal.isNullUid()) {
                return new ResolvedUser(TenantId.SYS_TENANT_ID, userIdInternal, null, false);
            } else if (customerIdInternal != null && !customerIdInternal.isNullUid()) {
                return new ResolvedUser(TenantId.SYS_TENANT_ID, null, customerIdInternal, true);
            }
        }

        // Use API key's user (for regular keys or internal without additional headers)
        return new ResolvedUser(apiKey.getTenantId(), apiKey.getUserId(), null, false);
    }

    private record ResolvedUser(TenantId tenantId, UserId userId, CustomerId customerId, boolean isPublicCustomer) {}

    @Override
    public boolean supports(Class<?> authentication) {
        return ApiKeyAuthenticationToken.class.isAssignableFrom(authentication);
    }

}
