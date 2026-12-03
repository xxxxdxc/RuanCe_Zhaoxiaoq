// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.edgequery;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.edgequery.query.EdgeQueryRequest;
import com.sconnect.server.common.data.edgequery.query.EdgeQueryResponse;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;

public interface EdgeQueryApiService {

    ListenableFuture<EdgeQueryResponse> processRequest(TenantId tenantId, CustomerId customerId, EdgeQueryRequest request);

    boolean isSupported();

}
