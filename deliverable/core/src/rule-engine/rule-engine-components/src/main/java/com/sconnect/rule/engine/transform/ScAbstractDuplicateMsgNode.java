// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.transform;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.queue.ScMsgCallback;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

public abstract class ScAbstractDuplicateMsgNode<C> extends ScAbstractTransformNode<C> {

    protected ListenableFuture<List<ScMsg>> duplicate(ScContext ctx, ScMsg msg) {
        ListenableFuture<List<EntityId>> newOriginatorsFuture = getNewOriginators(ctx, msg);
        return Futures.transform(newOriginatorsFuture, newOriginators -> {
            if (newOriginators == null || newOriginators.isEmpty()) {
                return Collections.emptyList();
            }
            if (newOriginators.size() == 1) {
                return Collections.singletonList(ctx.transformMsgOriginator(msg, newOriginators.get(0)));
            } else {
                return newOriginators.stream()
                        .map(newOriginator -> duplicateMsgForOriginator(msg, newOriginator))
                        .toList();
            }
        }, ctx.getDbCallbackExecutor());
    }

    private static ScMsg duplicateMsgForOriginator(ScMsg originalMsg, EntityId newOriginator) {
        return originalMsg.transform()
                .id(UUID.randomUUID()) // effectively creating a new message
                .originator(newOriginator)
                .callback(ScMsgCallback.EMPTY)
                .build();
    }

    protected abstract ListenableFuture<List<EntityId>> getNewOriginators(ScContext ctx, ScMsg msg);

}
