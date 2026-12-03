// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.security.system;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.AuthenticationException;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.common.data.security.UserCredentials;
import com.sconnect.server.common.data.security.model.UserPasswordPolicy;
import com.sconnect.server.common.data.security.model.mfa.PlatformTwoFaSettings;
import com.sconnect.server.exception.DataValidationException;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.model.token.AccessJwtToken;

public interface SystemSecurityService {

    void validatePasswordByPolicy(String password, UserPasswordPolicy passwordPolicy);

    void validateUserCredentials(TenantId tenantId, UserCredentials userCredentials, String username, String password) throws AuthenticationException;

    void validateTwoFaVerification(SecurityUser securityUser, boolean verificationSuccess, PlatformTwoFaSettings twoFaSettings);

    void validatePassword(String password, UserCredentials userCredentials) throws DataValidationException;

    String getBaseUrl(Authority authority, TenantId tenantId, CustomerId customerId, HttpServletRequest httpServletRequest);

    String getBaseUrl(TenantId tenantId, CustomerId customerId, HttpServletRequest httpServletRequest);

    void logLoginAction(User user, Object authenticationDetails, ActionType actionType, Exception e);

    void logLoginAction(User user, Object authenticationDetails, ActionType actionType, String provider, Exception e);

    AccessJwtToken createUserAccessToken(TenantId tenantId, UserId userId) throws SconnectException;

    AccessJwtToken createUserAccessTokenFromPublicId(TenantId tenantId, String publicId) throws SconnectException;

}
