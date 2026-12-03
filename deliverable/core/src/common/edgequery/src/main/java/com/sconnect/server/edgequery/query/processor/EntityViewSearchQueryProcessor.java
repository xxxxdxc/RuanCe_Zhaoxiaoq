// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntityViewSearchQueryFilter;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.data.RelationInfo;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

public class EntityViewSearchQueryProcessor extends AbstractEntitySearchQueryProcessor<EntityViewSearchQueryFilter> {

    public EntityViewSearchQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (EntityViewSearchQueryFilter) query.getEntityFilter());
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.ENTITY_VIEW;
    }

    @Override
    protected boolean check(RelationInfo relationInfo) {
        EntityData<?> ed = relationInfo.getTarget();
        return super.check(relationInfo) &&
                (filter.getEntityViewTypes() == null || filter.getEntityViewTypes().contains(ed.getFields().getType()));
    }

}
