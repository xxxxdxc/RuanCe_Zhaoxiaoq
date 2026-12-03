// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.async.DeferredResult;
import com.sconnect.integration.api.data.ContentType;

import java.util.Map;

public class BinaryHttpIntegrationMsg extends HttpIntegrationMsg<byte[]> {

    public BinaryHttpIntegrationMsg(Map<String, String> requestHeaders, byte[] msg, DeferredResult<ResponseEntity> callback) {
        super(requestHeaders, msg, callback);
    }

    @Override
    public ContentType getContentType() {
        return ContentType.BINARY;
    }

    @Override
    public byte[] getMsgInBytes() {
        return msg;
    }
}
