// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.queue;

import com.google.common.util.concurrent.SettableFuture;
import com.sconnect.server.common.data.id.EntityId;

import java.util.UUID;

public interface ScCallback {

    ScCallback EMPTY = new ScCallback() {

        @Override
        public void onSuccess() {

        }

        @Override
        public void onFailure(Throwable t) {

        }
    };

    default UUID getId() {
        return EntityId.NULL_UUID;
    }

    void onSuccess();

    void onFailure(Throwable t);

    static <V> ScCallback wrap(SettableFuture<V> future) {
        return new ScCallback() {
            @Override
            public void onSuccess() {
                future.set(null);
            }

            @Override
            public void onFailure(Throwable t) {
                future.setException(t);
            }
        };
    }

}
