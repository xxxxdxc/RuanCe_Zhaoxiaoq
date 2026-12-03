// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf.ctx.state.aggregation.function;

import com.sconnect.server.common.data.cf.configuration.aggregation.AggFunction;

import java.util.Optional;

public class CountAggEntry implements AggEntry {

    private long count = 0L;

    @Override
    public void update(Object value) {
        count++;
    }

    @Override
    public Optional<Object> result(Integer precision) {
        return Optional.of(count);
    }

    @Override
    public AggFunction getType() {
        return AggFunction.COUNT;
    }

}
