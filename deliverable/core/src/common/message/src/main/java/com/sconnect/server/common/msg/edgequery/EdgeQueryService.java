// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.msg.edgequery;

import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryObject;
import com.sconnect.server.common.data.edgequery.EdgeQueryState;
import com.sconnect.server.common.data.edgequery.ToCoreEdgeQueryMsg;
import com.sconnect.server.common.data.edgequery.ToCoreEdgeQueryRequest;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

public interface EdgeQueryService {

    void onUpdate(TenantId tenantId, EntityId entityId, Object entity);

    void onUpdate(TenantId tenantId, ObjectType objectType, EdgeQueryObject object);

    void onDelete(TenantId tenantId, EntityId entityId, Object entity);

    void onDelete(TenantId tenantId, ObjectType objectType, EdgeQueryObject object);

    void processSystemRequest(ToCoreEdgeQueryRequest request);

    void processSystemMsg(ToCoreEdgeQueryMsg request);

    boolean isApiEnabled();

    EdgeQueryState getState();

}
