// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

import com.google.common.util.concurrent.ListenableFuture;

public interface ScQueueHandler<Request extends ScQueueMsg, Response extends ScQueueMsg> {

    ListenableFuture<Response> handle(Request request);

    default Response constructErrorResponseMsg(Request request, Throwable cause) {
        return null;
    }

}
