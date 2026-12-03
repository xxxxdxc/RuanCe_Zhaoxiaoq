// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EdgeTypeFilter;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.List;

public class EdgeTypeQueryProcessor extends AbstractEntityProfileNameQueryProcessor<EdgeTypeFilter> {

    public EdgeTypeQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (EdgeTypeFilter) query.getEntityFilter(), EntityType.EDGE);
    }

    @Override
    protected String getEntityNameFilter(EdgeTypeFilter filter) {
        return filter.getEdgeNameFilter();
    }

    @Override
    protected List<String> getProfileNames(EdgeTypeFilter filter) {
        return filter.getEdgeTypes();
    }

}
