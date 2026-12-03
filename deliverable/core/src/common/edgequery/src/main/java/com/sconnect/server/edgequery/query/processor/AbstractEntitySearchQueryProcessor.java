// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntitySearchQueryFilter;
import com.sconnect.server.common.data.relation.EntitySearchDirection;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.data.RelationInfo;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.Set;
import java.util.UUID;

public abstract class AbstractEntitySearchQueryProcessor<T extends EntitySearchQueryFilter> extends AbstractRelationQueryProcessor<T> {


    public AbstractEntitySearchQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query, T filter) {
        super(repo, ctx, query, filter);
    }

    @Override
    public Set<UUID> getRootEntities() {
        return  Set.of(filter.getRootEntity().getId());
    }

    @Override
    public EntitySearchDirection getDirection() {
        return filter.getDirection();
    }

    @Override
    public int getMaxLevel() {
        return filter.getMaxLevel();
    }

    @Override
    public boolean isFetchLastLevelOnly() {
        return filter.isFetchLastLevelOnly();
    }

    public abstract EntityType getEntityType();

    @Override
    protected boolean check(RelationInfo relationInfo) {
        EntityData<?> target = relationInfo.getTarget();
        return (filter.getRelationType() == null || relationInfo.getType().equals(filter.getRelationType())) &&
                getEntityType().equals(target.getEntityType()) && super.matches(target);
    }

}
