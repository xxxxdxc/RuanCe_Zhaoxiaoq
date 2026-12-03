// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.mail;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;

public interface ScMailConfigTemplateService {
    JsonNode findAllMailConfigTemplates() throws IOException;
}
