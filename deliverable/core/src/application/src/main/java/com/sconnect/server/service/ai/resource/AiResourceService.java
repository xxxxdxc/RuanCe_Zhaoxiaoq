// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.resource;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.multipart.MultipartFile;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.UUID;

public interface AiResourceService {

    JsonNode getConfig(SecurityUser user);

    JsonNode upload(MultipartFile file, SecurityUser user) throws SconnectException;

    AiResourceContent download(UUID resourceId, SecurityUser user);

    void delete(UUID resourceId, SecurityUser user);

    record AiResourceContent(String name, String mediaType, byte[] data) {}

}
