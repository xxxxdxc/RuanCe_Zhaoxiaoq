// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query;

import lombok.Data;
import com.sconnect.server.common.data.query.ComplexOperation;
import com.sconnect.server.common.data.query.EntityFilter;

import java.util.List;

@Data
public abstract class EdgeQueryQuery {

    private final EntityFilter entityFilter;
    private final boolean hasKeyFilters;
    private final List<EdgeQueryFilter> keyFilters;
    private final ComplexOperation keyFiltersOperation;

}
