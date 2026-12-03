// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.security.auth.extractor;

import org.springframework.stereotype.Component;

import static com.sconnect.server.config.SconnectSecurityConfiguration.BEARER_HEADER_PREFIX;

@Component(value = "jwtHeaderTokenExtractor")
public class JwtHeaderTokenExtractor extends AbstractHeaderTokenExtractor {

    public JwtHeaderTokenExtractor() {
        super(BEARER_HEADER_PREFIX);
    }

}
