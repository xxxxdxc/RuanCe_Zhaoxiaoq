// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.stats.MessagesStats;

public interface ScQueueRequestTemplate<Request extends ScQueueMsg, Response extends ScQueueMsg> {

    void init();

    ListenableFuture<Response> send(Request request);

    ListenableFuture<Response> send(Request request, long timeoutNs);

    ListenableFuture<Response> send(Request request, Integer partition);

    void stop();

    void setMessagesStats(MessagesStats messagesStats);
}
