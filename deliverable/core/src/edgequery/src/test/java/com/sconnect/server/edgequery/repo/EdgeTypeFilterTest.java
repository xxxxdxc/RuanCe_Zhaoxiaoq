// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.repo;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edgequery.LatestTsKv;
import com.sconnect.server.common.data.edgequery.query.QueryResult;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.StringDataEntry;
import com.sconnect.server.common.data.query.EdgeTypeFilter;
import com.sconnect.server.common.data.query.EntityDataPageLink;
import com.sconnect.server.common.data.query.EntityDataQuery;
import com.sconnect.server.common.data.query.EntityDataSortOrder;
import com.sconnect.server.common.data.query.EntityKey;
import com.sconnect.server.common.data.query.EntityKeyType;
import com.sconnect.server.common.data.query.EntityKeyValueType;
import com.sconnect.server.common.data.query.FilterPredicateValue;
import com.sconnect.server.common.data.query.KeyFilter;
import com.sconnect.server.common.data.query.StringFilterPredicate;
import com.sconnect.server.edgequery.util.RepositoryUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

public class EdgeTypeFilterTest extends AbstractEDQTest {

    private Edge edge;
    private Edge edge2;
    private Edge edge3;


    @Before
    public void setUp() {
        edge = buildEdge("default", "Edge 1");
        edge2 = buildEdge("default", "Edge 2");
        edge3 = buildEdge("edge v2", "Edge 3");
        addOrUpdate(EntityType.EDGE, edge);
        addOrUpdate(EntityType.EDGE, edge2);
        addOrUpdate(EntityType.EDGE, edge3);
    }

    @After
    public void tearDown() {
    }

    @Test
    public void testFindTenantEdges() {
        // find edges with type "default"
        var result = repository.findEntityDataByQuery(tenantId, null, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(Collections.singletonList("default"), null, null), false);

        Assert.assertEquals(2, result.getTotalElements());
        Optional<QueryResult> firstView = result.getData().stream().filter(queryResult -> queryResult.getLatest().get(EntityKeyType.ENTITY_FIELD).get("name").getValue().equals("Edge 1")).findFirst();
        assertThat(firstView).isPresent();
        assertThat(firstView.get().getEntityId()).isEqualTo(edge.getId());
        assertThat(firstView.get().getLatest().get(EntityKeyType.ENTITY_FIELD).get("createdTime").getValue()).isEqualTo(String.valueOf(edge.getCreatedTime()));

        // find edges with types "default" and "edge v2"
        result = repository.findEntityDataByQuery(tenantId, null, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(Arrays.asList("default", "edge v2"), null, null), false);

        Assert.assertEquals(3, result.getTotalElements());
        Optional<QueryResult> thirdView = result.getData().stream().filter(queryResult -> queryResult.getLatest().get(EntityKeyType.ENTITY_FIELD).get("name").getValue().equals("Edge 3")).findFirst();
        assertThat(thirdView).isPresent();
        assertThat(thirdView.get().getEntityId()).isEqualTo(edge3.getId());
        assertThat(thirdView.get().getLatest().get(EntityKeyType.ENTITY_FIELD).get("createdTime").getValue()).isEqualTo(String.valueOf(edge.getCreatedTime()));

        // find entity view with type "day 3"
        result = repository.findEntityDataByQuery(tenantId, null, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("edge v3"), null, null), false);
        Assert.assertEquals(0, result.getTotalElements());

        // find entity view with name "%Edge%"
        result = repository.findEntityDataByQuery(tenantId, null, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("default"), "%Edge%", null), false);
        Assert.assertEquals(2, result.getTotalElements());

        // find entity view with name "Edge 1"
        result = repository.findEntityDataByQuery(tenantId, null, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("default"), "Edge 1", null), false);
        Assert.assertEquals(1, result.getTotalElements());

        // find entity view with name "%Edge 4%"
        result = repository.findEntityDataByQuery(tenantId, null, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("default"), "%Edge 4%", null), false);
        Assert.assertEquals(0, result.getTotalElements());

        // find entity view with key filter: name contains "Edge"
        KeyFilter containsNameFilter = getEntityViewNameKeyFilter(StringFilterPredicate.StringOperation.CONTAINS, "Edge", true);
        result = repository.findEntityDataByQuery(tenantId, null, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("default"), null, List.of(containsNameFilter)), false);
        Assert.assertEquals(2, result.getTotalElements());

        // find entity view with key filter: name starts with "edge" and matches case
        KeyFilter startsWithNameFilter = getEntityViewNameKeyFilter(StringFilterPredicate.StringOperation.STARTS_WITH, "edge", false);
        result = repository.findEntityDataByQuery(tenantId, null, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("default"), null, List.of(startsWithNameFilter)), false);
        Assert.assertEquals(0, result.getTotalElements());
    }

    @Test
    public void testFindCustomerEdges() {
        addOrUpdate(new LatestTsKv(edge.getId(), new BasicTsKvEntry(43, new StringDataEntry("state", "TEST")), 0L));

        var result = repository.findEntityDataByQuery(tenantId, customerId, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("default"), null, null), false);
        Assert.assertEquals(0, result.getTotalElements());

        edge.setCustomerId(customerId);
        edge2.setCustomerId(customerId);
        edge3.setCustomerId(customerId);
        addOrUpdate(EntityType.EDGE, edge);
        addOrUpdate(EntityType.EDGE, edge2);
        addOrUpdate(EntityType.EDGE, edge3);

        result = repository.findEntityDataByQuery(tenantId, customerId, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("default"), null, null), false);

        Assert.assertEquals(2, result.getTotalElements());
        Optional<QueryResult> firstView = result.getData().stream().filter(queryResult -> queryResult.getLatest().get(EntityKeyType.ENTITY_FIELD).get("name").getValue().equals("Edge 1")).findFirst();
        assertThat(firstView).isPresent();
        assertThat(firstView.get().getEntityId()).isEqualTo(edge.getId());
        assertThat(firstView.get().getLatest().get(EntityKeyType.ENTITY_FIELD).get("createdTime").getValue()).isEqualTo(String.valueOf(edge.getCreatedTime()));

        result = repository.findEntityDataByQuery(tenantId, customerId, RepositoryUtils.ALL_READ_PERMISSIONS, getEdgeTypeQuery(List.of("edge v3"), null, null), false);
        Assert.assertEquals(0, result.getTotalElements());
    }

    private Edge buildEdge(String type, String name) {
        Edge edge = new Edge();
        edge.setId(new EdgeId(UUID.randomUUID()));
        edge.setTenantId(tenantId);
        edge.setType(type);
        edge.setName(name);
        edge.setCreatedTime(42L);
        return edge;
    }

    private static EntityDataQuery getEdgeTypeQuery(List<String> edgeTypes, String edgeNameFilter, List<KeyFilter> keyFilters) {
        EdgeTypeFilter filter = new EdgeTypeFilter();
        filter.setEdgeTypes(edgeTypes);
        filter.setEdgeNameFilter(edgeNameFilter);
        var pageLink = new EntityDataPageLink(20, 0, null, new EntityDataSortOrder(new EntityKey(EntityKeyType.ENTITY_FIELD, "createdTime"), EntityDataSortOrder.Direction.DESC), false);

        var entityFields = Arrays.asList(new EntityKey(EntityKeyType.ENTITY_FIELD, "name"), new EntityKey(EntityKeyType.ENTITY_FIELD, "createdTime"));
        var latestValues = Arrays.asList(new EntityKey(EntityKeyType.TIME_SERIES, "state"));

        return new EntityDataQuery(filter, pageLink, entityFields, latestValues, keyFilters);
    }

    private static KeyFilter getEntityViewNameKeyFilter(StringFilterPredicate.StringOperation operation, String predicateValue, boolean ignoreCase) {
        KeyFilter nameFilter = new KeyFilter();
        nameFilter.setKey(new EntityKey(EntityKeyType.ENTITY_FIELD, "name"));
        var predicate = new StringFilterPredicate();
        predicate.setIgnoreCase(ignoreCase);
        predicate.setOperation(operation);
        predicate.setValue(new FilterPredicateValue<>(predicateValue));
        nameFilter.setPredicate(predicate);
        nameFilter.setValueType(EntityKeyValueType.STRING);
        return nameFilter;
    }

}
