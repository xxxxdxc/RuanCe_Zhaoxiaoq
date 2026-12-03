// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.msg.queue.ScCallback;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class MultipleScCallback implements ScCallback {
    @Getter
    private final UUID id;
    private final AtomicInteger counter;
    private final ScCallback callback;

    public MultipleScCallback(int count, ScCallback callback) {
        id = UUID.randomUUID();
        this.counter = new AtomicInteger(count);
        this.callback = callback;
    }

    @Override
    public void onSuccess() {
        onSuccess(1);
    }

    public void onSuccess(int number) {
        log.trace("[{}][{}] onSuccess({})", id, callback.getId(), number);
        if (counter.addAndGet(-number) <= 0) {
            log.trace("[{}][{}] Done.", id, callback.getId());
            callback.onSuccess();
        }
    }

    @Override
    public void onFailure(Throwable t) {
        log.warn("[{}][{}] onFailure.", id, callback.getId(), t);
        callback.onFailure(t);
    }
}
