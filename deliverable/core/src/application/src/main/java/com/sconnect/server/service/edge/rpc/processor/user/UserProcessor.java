// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.user;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.UserCredentialsUpdateMsg;
import com.sconnect.server.gen.edge.v1.UserUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.EdgeProcessor;

public interface UserProcessor extends EdgeProcessor {

    ListenableFuture<Void> processUserMsgFromEdge(TenantId tenantId, Edge edge, UserUpdateMsg userUpdateMsg, EdgeVersion edgeVersion);

    ListenableFuture<Void> processUserCredentialsMsgFromEdge(TenantId tenantId, Edge edge, UserCredentialsUpdateMsg userCredentialsUpdateMsg);

}
