// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.ruleengine;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.ScMsgCallback;
import com.sconnect.server.gen.transport.TransportProtos;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Created by ashvayka on 27.03.18.
 */
@Service
@Slf4j
public class DefaultRuleEngineCallService implements RuleEngineCallService {

    private final ScClusterService clusterService;

    private ScheduledExecutorService executor;

    private final ConcurrentMap<UUID, Consumer<ScMsg>> requests = new ConcurrentHashMap<>();

    public DefaultRuleEngineCallService(ScClusterService clusterService) {
        this.clusterService = clusterService;
    }

    @PostConstruct
    public void initExecutor() {
        executor = SconnectExecutors.newSingleThreadScheduledExecutor("re-rest-callback");
    }

    @PreDestroy
    public void shutdownExecutor() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    @Override
    public void processRestApiCallToRuleEngine(TenantId tenantId, UUID requestId, ScMsg request, boolean useQueueFromScMsg, Consumer<ScMsg> responseConsumer) {
        log.trace("[{}] Processing REST API call to rule engine: [{}] for entity: [{}]", tenantId, requestId, request.getOriginator());
        requests.put(requestId, responseConsumer);
        sendRequestToRuleEngine(tenantId, request, useQueueFromScMsg);
        scheduleTimeout(request, requestId, requests);
    }

    @Override
    public void onQueueMsg(TransportProtos.RestApiCallResponseMsgProto restApiCallResponseMsg, ScCallback callback) {
        UUID requestId = new UUID(restApiCallResponseMsg.getRequestIdMSB(), restApiCallResponseMsg.getRequestIdLSB());
        Consumer<ScMsg> consumer = requests.remove(requestId);
        if (consumer != null) {
            consumer.accept(ScMsg.fromProto(null, restApiCallResponseMsg.getResponseProto(), ScMsgCallback.EMPTY));
        } else {
            log.trace("[{}] Unknown or stale rest api call response received", requestId);
        }
        callback.onSuccess();
    }

    private void sendRequestToRuleEngine(TenantId tenantId, ScMsg msg, boolean useQueueFromScMsg) {
        clusterService.pushMsgToRuleEngine(tenantId, msg.getOriginator(), msg, useQueueFromScMsg, null);
    }

    private void scheduleTimeout(ScMsg request, UUID requestId, ConcurrentMap<UUID, Consumer<ScMsg>> requestsMap) {
        long expirationTime = Long.parseLong(request.getMetaData().getValue("expirationTime"));
        long timeout = Math.max(0, expirationTime - System.currentTimeMillis());
        log.trace("[{}] processing the request: [{}]", this.hashCode(), requestId);
        executor.schedule(() -> {
            Consumer<ScMsg> consumer = requestsMap.remove(requestId);
            if (consumer != null) {
                log.trace("[{}] request timeout detected: [{}]", this.hashCode(), requestId);
                consumer.accept(null);
            }
        }, timeout, TimeUnit.MILLISECONDS);
    }
}
