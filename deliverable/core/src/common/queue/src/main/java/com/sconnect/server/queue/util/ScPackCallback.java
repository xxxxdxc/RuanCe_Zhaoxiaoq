// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.util;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.msg.queue.ScCallback;

import java.util.UUID;

@Slf4j
public class ScPackCallback<T> implements ScCallback {
    private final ScPackProcessingContext<T> ctx;
    @Getter
    private final UUID id;

    public ScPackCallback(UUID id, ScPackProcessingContext<T> ctx) {
        log.trace("[{}] CALLBACK CREATED", id);
        this.id = id;
        this.ctx = ctx;
    }

    @Override
    public void onSuccess() {
        log.trace("[{}] ON SUCCESS", id);
        ctx.onSuccess(id);
    }

    @Override
    public void onFailure(Throwable t) {
        log.trace("[{}] ON FAILURE", id, t);
        ctx.onFailure(id, t);
    }
}
