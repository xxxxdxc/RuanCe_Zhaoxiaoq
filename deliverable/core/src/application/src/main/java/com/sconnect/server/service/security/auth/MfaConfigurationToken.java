// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.security.auth;

import com.sconnect.server.service.security.model.SecurityUser;

public class MfaConfigurationToken extends AbstractJwtAuthenticationToken {
    public MfaConfigurationToken(SecurityUser securityUser) {
        super(securityUser);
    }
}
