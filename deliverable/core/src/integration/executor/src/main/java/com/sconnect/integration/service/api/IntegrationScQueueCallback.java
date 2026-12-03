// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;

import java.util.concurrent.ExecutorService;

@Slf4j
@RequiredArgsConstructor
public class IntegrationScQueueCallback implements ScQueueCallback {

    private final ExecutorService callbackExecutor;
    private final IntegrationCallback<Void> callback;

    @Override
    public void onSuccess(ScQueueMsgMetadata metadata) {
        try {
            callbackExecutor.submit(() -> callback.onSuccess(null));
        } catch (Exception e) {
            log.warn("Failed to submit success callback", e);
            try {
                callback.onError(e);
            } catch (Exception inner) {
                log.warn("Failed to invoke failure callback directly", inner);
            }
        }
    }

    @Override
    public void onFailure(Throwable t) {
        try {
            callbackExecutor.submit(() -> callback.onError(t));
        } catch (Exception e) {
            log.warn("Failed to submit failure callback for error: {}", t.getMessage(), e);
            try {
                callback.onError(t);
            } catch (Exception inner) {
                log.warn("Failed to invoke failure callback directly", inner);
            }
        }
    }

}
