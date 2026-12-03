// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.data.id.EntityId;

import java.util.List;

@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ParentEntitiesRelationsQuery.class, name = "relationsQuery"),
        @JsonSubTypes.Type(value = ParentEntitiesGroup.class, name = "group"),
        @JsonSubTypes.Type(value = ParentEntitiesSingleEntity.class, name = "single")})
public interface ParentEntitiesQuery {

    ListenableFuture<List<EntityId>> getParentEntitiesAsync(ScContext ctx);

    ListenableFuture<List<EntityId>> getLocalParentEntitiesAsync(ScContext ctx);

    ListenableFuture<List<EntityId>> getChildEntitiesAsync(ScContext ctx, EntityId parentEntityId);

    boolean useParentEntitiesOnlyForSimpleAggregation();

}
