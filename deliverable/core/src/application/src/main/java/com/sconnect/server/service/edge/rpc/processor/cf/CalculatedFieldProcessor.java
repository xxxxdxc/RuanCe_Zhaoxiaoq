// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.processor.cf;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.CalculatedFieldUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.EdgeProcessor;

public interface CalculatedFieldProcessor extends EdgeProcessor {

    ListenableFuture<Void> processCalculatedFieldMsgFromEdge(TenantId tenantId, Edge edge, CalculatedFieldUpdateMsg calculatedFieldUpdateMsg);

}
