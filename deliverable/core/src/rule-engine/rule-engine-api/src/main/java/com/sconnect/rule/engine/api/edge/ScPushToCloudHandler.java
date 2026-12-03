// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api.edge;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.ScMsg;

/**
 * Converts a message of the "push to cloud" rule node into a cloud event and stores it in the
 * local cloud queue.
 * <p>
 * The rule node lives in the shared rule engine components, but only the edge runtime is able to
 * store cloud events. The edge registers an implementation here on startup; the cloud side leaves
 * the holder empty because the node is restricted to edge rule chains.
 */
public interface ScPushToCloudHandler {

    /**
     * Stores the given message for the upload to the cloud.
     *
     * @param defaultScope attribute scope configured on the node, used when the message metadata
     *                     does not carry one
     * @return a future that completes once the event is persisted in the local cloud queue
     */
    ListenableFuture<Void> pushToCloud(TenantId tenantId, ScMsg msg, String defaultScope);

}
