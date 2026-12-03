// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntityTypeFilter;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

public class EntityTypeQueryProcessor extends AbstractSimpleQueryProcessor<EntityTypeFilter> {

    public EntityTypeQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (EntityTypeFilter) query.getEntityFilter(), ((EntityTypeFilter) query.getEntityFilter()).getEntityType());
    }

    @Override
    protected boolean matches(EntityData ed) {
        return super.matches(ed);
    }

}
