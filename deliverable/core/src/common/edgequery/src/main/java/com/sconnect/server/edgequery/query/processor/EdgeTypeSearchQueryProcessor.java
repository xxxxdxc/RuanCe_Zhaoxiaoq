// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EdgeSearchQueryFilter;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.data.RelationInfo;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

public class EdgeTypeSearchQueryProcessor extends AbstractEntitySearchQueryProcessor<EdgeSearchQueryFilter> {

    public EdgeTypeSearchQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (EdgeSearchQueryFilter) query.getEntityFilter());
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.EDGE;
    }

    @Override
    protected boolean check(RelationInfo relationInfo) {
        EntityData<?> ed = relationInfo.getTarget();
        return super.check(relationInfo) &&
                (filter.getEdgeTypes() == null || filter.getEdgeTypes().contains(ed.getFields().getType()));
    }

}
