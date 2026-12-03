// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.query.ComplexOperation;
import com.sconnect.server.common.data.query.EntityDataSortOrder;
import com.sconnect.server.common.data.query.EntityFilter;
import com.sconnect.server.common.data.query.EntityKeyType;
import com.sconnect.server.common.data.util.CollectionsUtil;

import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Getter
public class EdgeQueryDataQuery extends EdgeQueryQuery {

    private final int pageSize;
    private final int page;
    private final boolean hasTextSearch;
    private final String textSearch;
    private final boolean defaultSort;
    private final DataKey sortKey;
    private final EntityDataSortOrder.Direction sortDirection;
    private final List<DataKey> entityFields;
    private final List<DataKey> latestValues;

    @Builder
    public EdgeQueryDataQuery(EntityFilter entityFilter, List<EdgeQueryFilter> keyFilters, ComplexOperation keyFiltersOperation,
                         int pageSize, int page, String textSearch, DataKey sortKey, EntityDataSortOrder.Direction sortDirection,
                         List<DataKey> entityFields, List<DataKey> latestValues) {
        super(entityFilter, CollectionsUtil.isNotEmpty(keyFilters), keyFilters, keyFiltersOperation);
        this.pageSize = pageSize;
        this.page = page;
        this.hasTextSearch = StringUtils.isNotBlank(textSearch);
        this.textSearch = textSearch;
        this.defaultSort = EntityKeyType.ENTITY_FIELD.equals(sortKey.type()) && "createdTime".equals(sortKey.key()) && EntityDataSortOrder.Direction.DESC.equals(sortDirection);
        this.sortKey = sortKey;
        this.sortDirection = sortDirection;
        this.entityFields = entityFields;
        this.latestValues = latestValues;
    }

}
