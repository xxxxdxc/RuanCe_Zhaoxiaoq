// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.query;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.edgequery.query.EdgeQueryRequest;
import com.sconnect.server.common.data.edgequery.query.EdgeQueryResponse;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.edgequery.EdgeQueryApiService;

@Service
@Slf4j
@ConditionalOnMissingBean(value = EdgeQueryApiService.class, ignored = DummyEdgeQueryApiService.class)
public class DummyEdgeQueryApiService implements EdgeQueryApiService {

    @Override
    public ListenableFuture<EdgeQueryResponse> processRequest(TenantId tenantId, CustomerId customerId, EdgeQueryRequest request) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isSupported() {
        return false;
    }

}
