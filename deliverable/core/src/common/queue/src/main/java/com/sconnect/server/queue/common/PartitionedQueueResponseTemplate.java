// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.common;

import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.stats.MessagesStats;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueHandler;
import com.sconnect.server.queue.ScQueueMsg;
import com.sconnect.server.queue.ScQueueMsgMetadata;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.consumer.PartitionedQueueConsumerManager;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

@Slf4j
public class PartitionedQueueResponseTemplate<Request extends ScQueueMsg, Response extends ScQueueMsg> extends AbstractScQueueTemplate {

    @Getter
    private final PartitionedQueueConsumerManager<Request> requestConsumer;
    private final ScQueueProducer<Response> responseProducer;

    private final ScQueueHandler<Request, Response> handler;
    private final long pollInterval;
    private final int maxPendingRequests;
    private final long requestTimeout;
    private final MessagesStats stats;

    private final ScheduledExecutorService scheduler;
    private final ExecutorService callbackExecutor;

    private final AtomicInteger pendingRequestCount = new AtomicInteger();

    @Builder
    public PartitionedQueueResponseTemplate(String key,
                                            ScQueueHandler<Request, Response> handler,
                                            String requestsTopic,
                                            Function<TopicPartitionInfo, ScQueueConsumer<Request>> consumerCreator,
                                            ScQueueProducer<Response> responseProducer,
                                            long pollInterval,
                                            long requestTimeout,
                                            int maxPendingRequests,
                                            ExecutorService consumerExecutor,
                                            ExecutorService callbackExecutor,
                                            ExecutorService consumerTaskExecutor,
                                            MessagesStats stats) {
        this.scheduler = SconnectExecutors.newSingleThreadScheduledExecutor(key + "-queue-response-template-scheduler");
        this.callbackExecutor = callbackExecutor;
        this.handler = handler;
        this.requestConsumer = PartitionedQueueConsumerManager.<Request>create()
                .queueKey(key + "-requests")
                .topic(requestsTopic)
                .pollInterval(pollInterval)
                .msgPackProcessor((requests, consumer, consumerKey, config) -> processRequests(requests, consumer))
                .consumerCreator((config, tpi) -> consumerCreator.apply(tpi))
                .consumerExecutor(consumerExecutor)
                .scheduler(scheduler)
                .taskExecutor(consumerTaskExecutor)
                .build();
        this.responseProducer = responseProducer;
        this.pollInterval = pollInterval;
        this.maxPendingRequests = maxPendingRequests;
        this.requestTimeout = requestTimeout;
        this.stats = stats;
    }

    private void processRequests(List<Request> requests, ScQueueConsumer<Request> consumer) {
        while (pendingRequestCount.get() >= maxPendingRequests) {
            try {
                Thread.sleep(pollInterval);
            } catch (InterruptedException e) {
                log.trace("Failed to wait until the server has capacity to handle new requests", e);
            }
        }

        requests.forEach(request -> {
            long currentTime = System.currentTimeMillis();
            long expireTs = bytesToLong(request.getHeaders().get(EXPIRE_TS_HEADER));
            if (expireTs >= currentTime) {
                byte[] requestIdHeader = request.getHeaders().get(REQUEST_ID_HEADER);
                if (requestIdHeader == null) {
                    log.error("[{}] Missing requestId in header", request);
                    return;
                }
                byte[] responseTopicHeader = request.getHeaders().get(RESPONSE_TOPIC_HEADER);
                if (responseTopicHeader == null) {
                    log.error("[{}] Missing response topic in header", request);
                    return;
                }
                UUID requestId = bytesToUuid(requestIdHeader);
                String responseTopic = bytesToString(responseTopicHeader);
                try {
                    pendingRequestCount.getAndIncrement();
                    stats.incrementTotal();
                    AsyncCallbackTemplate.withCallbackAndTimeout(handler.handle(request),
                            response -> {
                                pendingRequestCount.decrementAndGet();
                                response.getHeaders().put(REQUEST_ID_HEADER, uuidToBytes(requestId));
                                TopicPartitionInfo tpi = TopicPartitionInfo.builder().topic(responseTopic).build();
                                responseProducer.send(tpi, response, new ScQueueCallback() {
                                    @Override
                                    public void onSuccess(ScQueueMsgMetadata metadata) {
                                        stats.incrementSuccessful();
                                    }

                                    @Override
                                    public void onFailure(Throwable t) {
                                        log.error("[{}] Failed to send response {}", requestId, response, t);
                                        sendErrorResponse(requestId, tpi, request, t);
                                        stats.incrementFailed();
                                    }
                                });
                            },
                            e -> {
                                pendingRequestCount.decrementAndGet();
                                if (e.getCause() != null && e.getCause() instanceof TimeoutException) {
                                    log.warn("[{}] Timeout to process the request: {}", requestId, request, e);
                                } else {
                                    log.trace("[{}] Failed to process the request: {}", requestId, request, e);
                                }
                                stats.incrementFailed();
                            },
                            requestTimeout,
                            scheduler,
                            callbackExecutor);
                } catch (Throwable e) {
                    pendingRequestCount.decrementAndGet();
                    log.warn("[{}] Failed to process the request: {}", requestId, request, e);
                    stats.incrementFailed();
                }
            }
        });
        consumer.commit();
    }

    private void sendErrorResponse(UUID requestId, TopicPartitionInfo tpi, Request request, Throwable cause) {
        Response errorResponseMsg = handler.constructErrorResponseMsg(request, cause);
        if (errorResponseMsg != null) {
            errorResponseMsg.getHeaders().put(REQUEST_ID_HEADER, uuidToBytes(requestId));
            responseProducer.send(tpi, errorResponseMsg, null);
        }
    }

    public void subscribe(Set<TopicPartitionInfo> partitions) {
        requestConsumer.update(partitions);
    }

    public void stop() {
        if (requestConsumer != null) {
            requestConsumer.stop();
            requestConsumer.awaitStop();
        }
        if (responseProducer != null) {
            responseProducer.stop();
        }
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

}
