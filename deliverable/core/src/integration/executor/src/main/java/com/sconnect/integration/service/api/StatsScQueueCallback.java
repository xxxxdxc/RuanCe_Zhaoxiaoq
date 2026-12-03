// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.api;

import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.stats.MessagesStats;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueMsgMetadata;

@RequiredArgsConstructor
public class StatsScQueueCallback implements ScQueueCallback {

    private final ScQueueCallback callback;
    private final MessagesStats stats;

    @Override
    public void onSuccess(ScQueueMsgMetadata metadata) {
        stats.incrementSuccessful();
        if (callback != null) {
            callback.onSuccess(metadata);
        }
    }

    @Override
    public void onFailure(Throwable t) {
        stats.incrementFailed();
        if (callback != null) {
            callback.onFailure(t);
        }
    }
}
