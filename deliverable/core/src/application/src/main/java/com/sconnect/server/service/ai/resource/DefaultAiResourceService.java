// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.resource;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.thingsboard.ai.common.channel.ChannelProtocol;
import org.thingsboard.ai.common.channel.ResourceOperationRequest;
import org.thingsboard.ai.common.channel.ResourceUploadRequest;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.ScAiService;
import com.sconnect.server.service.ai.transport.ScAiOperation;
import com.sconnect.server.service.ai.transport.ScAiOperations;
import com.sconnect.server.service.security.model.SecurityUser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

@Service
@ScCoreComponent
@RequiredArgsConstructor
class DefaultAiResourceService implements AiResourceService {

    private final ScAiService scAiService;
    private final ScAiOperations operations;

    @Override
    public JsonNode getConfig(SecurityUser user) {
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.RESOURCE_CONFIG, null), user, tokenProvider), user, false);
    }

    @Override
    public JsonNode upload(MultipartFile file, SecurityUser user) throws SconnectException {
        if (file == null || file.isEmpty()) {
            throw new SconnectException("The file is empty", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        long maxSize = getConfig(user).path("maxSize").asLong(0);
        if (maxSize > 0 && file.getSize() > maxSize) {
            throw new SconnectException("The file is too large: " + file.getOriginalFilename(), SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        String data;
        try {
            data = base64(file);
        } catch (IOException e) {
            throw new SconnectException("Failed to read the file", e, SconnectErrorCode.GENERAL);
        }
        var request = new ResourceUploadRequest(file.getOriginalFilename(), file.getContentType(), data);
        return scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.RESOURCE_UPLOAD, request), user, tokenProvider), user, false);
    }

    private static String base64(MultipartFile file) throws IOException {
        var encoded = new ByteArrayOutputStream((int) Math.min(Integer.MAX_VALUE - 8, (file.getSize() + 2) / 3 * 4));
        try (InputStream in = file.getInputStream(); OutputStream encoder = Base64.getEncoder().wrap(encoded)) {
            in.transferTo(encoder);
        }
        return encoded.toString(StandardCharsets.ISO_8859_1);
    }

    @Override
    public AiResourceContent download(UUID resourceId, SecurityUser user) {
        JsonNode content = scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.RESOURCE_GET, new ResourceOperationRequest(resourceId)), user, tokenProvider), user, false);
        return new AiResourceContent(content.path("name").asText(), content.path("mediaType").asText(),
                Base64.getDecoder().decode(content.path("data").asText()));
    }

    @Override
    public void delete(UUID resourceId, SecurityUser user) {
        scAiService.process(tokenProvider -> operations.execute(
                new ScAiOperation(ChannelProtocol.RESOURCE_DELETE, new ResourceOperationRequest(resourceId)), user, tokenProvider), user, false);
    }

}
