// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edgequery;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.edgequery.query.EdgeQueryRequest;
import com.sconnect.server.common.data.edgequery.query.EdgeQueryResponse;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.edgequery.EdgeQueryApiService;
import com.sconnect.server.edgequery.state.EdgeQueryPartitionService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.FromEdgeQueryMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeQueryMsg;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.provider.EdgeQueryClientQueueFactory;

import java.util.UUID;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Service
@Slf4j
@RequiredArgsConstructor
@ConditionalOnExpression("'${queue.edgeQuery.api.supported:true}' == 'true' && ('${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' || '${service.type:null}'=='" + ScServiceTypes.CORE + "')")
public class DefaultEdgeQueryApiService implements EdgeQueryApiService {

    private final EdgeQueryPartitionService edgeQueryPartitionService;
    private final EdgeQueryClientQueueFactory queueFactory;
    private ScQueueRequestTemplate<ScProtoQueueMsg<ToEdgeQueryMsg>, ScProtoQueueMsg<FromEdgeQueryMsg>> requestTemplate;

    @PostConstruct
    private void init() {
        requestTemplate = queueFactory.createEdgeQueryRequestTemplate();
        requestTemplate.init();
    }

    @Override
    public ListenableFuture<EdgeQueryResponse> processRequest(TenantId tenantId, CustomerId customerId, EdgeQueryRequest request) {
        var requestMsg = ToEdgeQueryMsg.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setTs(System.currentTimeMillis())
                .setRequestMsg(TransportProtos.EdgeQueryRequestMsg.newBuilder()
                        .setValue(JacksonUtil.toString(request))
                        .build());
        if (customerId != null && !customerId.isNullUid()) {
            requestMsg.setCustomerIdMSB(customerId.getId().getMostSignificantBits());
            requestMsg.setCustomerIdLSB(customerId.getId().getLeastSignificantBits());
        }

        UUID key = UUID.randomUUID();
        Integer partition = edgeQueryPartitionService.resolvePartition(tenantId, key);
        ListenableFuture<ScProtoQueueMsg<FromEdgeQueryMsg>> resultFuture = requestTemplate.send(new ScProtoQueueMsg<>(key, requestMsg.build()), partition);
        return Futures.transform(resultFuture, msg -> {
            TransportProtos.EdgeQueryResponseMsg responseMsg = msg.getValue().getResponseMsg();
            return JacksonUtil.fromString(responseMsg.getValue(), EdgeQueryResponse.class);
        }, MoreExecutors.directExecutor());
    }

    @Override
    public boolean isSupported() {
        return true;
    }

    @PreDestroy
    private void stop() {
        requestTemplate.stop();
    }

}
