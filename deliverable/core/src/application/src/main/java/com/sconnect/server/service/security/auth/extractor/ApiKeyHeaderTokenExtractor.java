// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.security.auth.extractor;

import org.springframework.stereotype.Component;

import static com.sconnect.server.config.SconnectSecurityConfiguration.API_KEY_HEADER_PREFIX;

@Component(value = "apiKeyHeaderTokenExtractor")
public class ApiKeyHeaderTokenExtractor extends AbstractHeaderTokenExtractor {

    public ApiKeyHeaderTokenExtractor() {
        super(API_KEY_HEADER_PREFIX);
    }

}
