// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.sql.query;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryObject;
import com.sconnect.server.common.data.edgequery.EdgeQueryState;
import com.sconnect.server.common.data.edgequery.ToCoreEdgeQueryMsg;
import com.sconnect.server.common.data.edgequery.ToCoreEdgeQueryRequest;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.edgequery.EdgeQueryService;

@Service
@ConditionalOnMissingBean(value = EdgeQueryService.class, ignored = DummyEdgeQueryService.class)
public class DummyEdgeQueryService implements EdgeQueryService {

    @Override
    public void onUpdate(TenantId tenantId, EntityId entityId, Object entity) {}

    @Override
    public void onUpdate(TenantId tenantId, ObjectType objectType, EdgeQueryObject object) {}

    @Override
    public void onDelete(TenantId tenantId, EntityId entityId, Object entity) {}

    @Override
    public void onDelete(TenantId tenantId, ObjectType objectType, EdgeQueryObject object) {}

    @Override
    public void processSystemRequest(ToCoreEdgeQueryRequest request) {}

    @Override
    public void processSystemMsg(ToCoreEdgeQueryMsg request) {}

    @Override
    public boolean isApiEnabled() {
        return getState().isApiEnabled();
    }

    @Override
    public EdgeQueryState getState() {
        return new EdgeQueryState();
    }

}
