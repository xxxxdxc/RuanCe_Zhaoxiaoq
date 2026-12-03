// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query;

import lombok.Builder;
import com.sconnect.server.common.data.query.ComplexOperation;
import com.sconnect.server.common.data.query.EntityFilter;

import java.util.List;

public class EdgeQueryCountQuery extends EdgeQueryQuery {

    @Builder
    EdgeQueryCountQuery(EntityFilter entityFilter, boolean hasKeyFilters, List<EdgeQueryFilter> keyFilters, ComplexOperation keyFiltersOperation) {
        super(entityFilter, hasKeyFilters, keyFilters, keyFiltersOperation);
    }

}
