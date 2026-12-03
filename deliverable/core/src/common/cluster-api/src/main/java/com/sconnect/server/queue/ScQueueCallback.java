// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

public interface ScQueueCallback {

    ScQueueCallback EMPTY = new ScQueueCallback() {

        @Override
        public void onSuccess(ScQueueMsgMetadata metadata) {

        }

        @Override
        public void onFailure(Throwable t) {

        }
    };

    void onSuccess(ScQueueMsgMetadata metadata);

    void onFailure(Throwable t);

}
