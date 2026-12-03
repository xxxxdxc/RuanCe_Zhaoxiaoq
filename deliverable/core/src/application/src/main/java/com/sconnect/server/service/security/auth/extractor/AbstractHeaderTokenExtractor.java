// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.security.auth.extractor;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AuthenticationServiceException;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.config.SconnectSecurityConfiguration;

public abstract class AbstractHeaderTokenExtractor implements TokenExtractor {

    private final String headerPrefix;

    protected AbstractHeaderTokenExtractor(String headerPrefix) {
        this.headerPrefix = headerPrefix;
    }

    @Override
    public String extract(HttpServletRequest request) {
        String header = request.getHeader(SconnectSecurityConfiguration.AUTHORIZATION_HEADER);
        if (StringUtils.isBlank(header)) {
            header = request.getHeader(SconnectSecurityConfiguration.AUTHORIZATION_HEADER_V2);
            if (StringUtils.isBlank(header)) {
                throw new AuthenticationServiceException("Authorization header cannot be blank!");
            }
        }

        if (header.length() < headerPrefix.length()) {
            throw new AuthenticationServiceException("Invalid authorization header size.");
        }

        return header.substring(headerPrefix.length());
    }

}
