// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.util;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.msg.ScMsg;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;
import java.util.function.BiFunction;

/**
 * A utility class designed to manage a queue of messages for a specific entity, ensuring that
 * message processing is synchronized on a per-entity basis. This is achieved through the use of a semaphore,
 * allowing only one message at a time to be processed for each entity ID, thus preventing race conditions
 * and ensuring thread-safe operations.
 * <p>
 * This class is especially useful in scenarios where the order of message processing and
 * resource access synchronization are crucial, such as updating caches or databases in a concurrent environment.
 */
@Data
@Slf4j
public class SemaphoreWithScMsgQueue {

    private final EntityId entityId;
    private final Semaphore semaphore = new Semaphore(1);
    private final Queue<ScMsgScContextBiFunction> queue = new ConcurrentLinkedQueue<>();

    /**
     * Adds a message to the queue for asynchronous processing and attempts to process the queue if possible.
     * This method is thread-safe and ensures that messages are processed in the order they were added,
     * with each message for a specific entity being processed one at a time due to the semaphore control.
     *
     * @param msg                   The message to be processed.
     * @param ctx                   The context in which the message should be processed.
     * @param msgProcessingFunction The function that defines how the message will be processed.
     */
    public void addToQueueAndTryProcess(ScMsg msg, ScContext ctx, BiFunction<ScContext, ScMsg, ListenableFuture<ScMsg>> msgProcessingFunction) {
        queue.add(new ScMsgScContextBiFunction(msg, ctx, msgProcessingFunction));
        tryProcessQueue();
    }

    /**
     * Attempts to process the next message in the queue. If the semaphore is available (indicating
     * that no other message for the same entity is currently being processed), this method will
     * acquire the semaphore and start processing the message. If the semaphore is not available,
     * this method will return immediately, ensuring that messages are processed sequentially
     * for each entity.
     * <p>
     * This method is automatically called after adding a message to the queue to ensure
     * that the queue is processed promptly.
     */
    private void tryProcessQueue() {
        while (!queue.isEmpty()) {
            // The semaphore have to be acquired before EACH poll and released before NEXT poll.
            // Otherwise, some message will remain unprocessed in queue
            if (!semaphore.tryAcquire()) {
                return;
            }
            ScMsgScContextBiFunction scMsgScContext = null;
            try {
                scMsgScContext = queue.poll();
                if (scMsgScContext == null) {
                    semaphore.release();
                    continue;
                }
                final ScMsg msg = scMsgScContext.msg();
                if (!msg.getCallback().isMsgValid()) {
                    log.trace("[{}] Skipping non-valid message [{}]", entityId, msg);
                    semaphore.release();
                    continue;
                }
                //DO PROCESSING
                final ScContext ctx = scMsgScContext.ctx();
                final ListenableFuture<ScMsg> resultMsgFuture = scMsgScContext.biFunction().apply(ctx, msg);
                DonAsynchron.withCallback(resultMsgFuture, resultMsg -> {
                    try {
                        ctx.tellSuccess(resultMsg);
                    } finally {
                        semaphore.release();
                        tryProcessQueue();
                    }
                }, t -> {
                    try {
                        ctx.tellFailure(msg, t);
                    } finally {
                        semaphore.release();
                        tryProcessQueue();
                    }
                }, ctx.getDbCallbackExecutor());
            } catch (Throwable t) {
                semaphore.release();
                if (scMsgScContext == null) { // if no message polled, the loop become infinite, will throw exception
                    log.error("[{}] Failed to process ScMsgScContext queue", entityId, t);
                    throw t;
                }
                ScMsg msg = scMsgScContext.msg();
                ScContext ctx = scMsgScContext.ctx();
                log.debug("[{}] Failed to process message: {}", entityId, msg, t);
                ctx.tellFailure(msg, t); // you are not allowed to throw here, because queue will remain unprocessed
                continue; // We are probably the last who process the queue. We have to continue poll until get successful callback or queue is empty
            }
            break; //submitted async exact one task. next poll will try on callback
        }
    }

    /**
     * A utility record to hold the tuple of a {@link ScMsg}, {@link ScContext}, and the message processing function.
     * This facilitates passing these three elements as a single object within the queue.
     */
    private record ScMsgScContextBiFunction(ScMsg msg, ScContext ctx,
                                            BiFunction<ScContext, ScMsg, ListenableFuture<ScMsg>> biFunction) {
    }

}
