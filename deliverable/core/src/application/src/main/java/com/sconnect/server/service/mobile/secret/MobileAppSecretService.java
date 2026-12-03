// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.mobile.secret;

import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.security.model.JwtPair;
import com.sconnect.server.service.security.model.SecurityUser;

public interface MobileAppSecretService {

    String generateMobileAppSecret(SecurityUser securityUser);

    JwtPair getJwtPair(String secret) throws SconnectException;

}
