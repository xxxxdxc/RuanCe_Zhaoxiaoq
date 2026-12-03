// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntityViewTypeFilter;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.List;

public class EntityViewTypeQueryProcessor extends AbstractEntityProfileNameQueryProcessor<EntityViewTypeFilter> {

    public EntityViewTypeQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (EntityViewTypeFilter) query.getEntityFilter(), EntityType.ENTITY_VIEW);
    }

    @Override
    protected String getEntityNameFilter(EntityViewTypeFilter filter) {
        return filter.getEntityViewNameFilter();
    }

    @Override
    protected List<String> getProfileNames(EntityViewTypeFilter filter) {
        return filter.getEntityViewTypes();
    }

}
