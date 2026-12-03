// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.server.common.msg.queue.ScCallback;

class IntegrationApiCallback implements IntegrationCallback<Void> {

    private final ScCallback callback;

    public IntegrationApiCallback(ScCallback callback) {
        this.callback = callback;
    }

    @Override
    public void onSuccess(Void msg) {
        callback.onSuccess();
    }

    @Override
    public void onError(Throwable e) {
        callback.onFailure(e);
    }
}
