// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.async.DeferredResult;

public interface IntegrationHttpMsgProcessor<T> {

    void process(SconnectPlatformIntegration<T> integration, DeferredResult<ResponseEntity> result, T msg);

}
