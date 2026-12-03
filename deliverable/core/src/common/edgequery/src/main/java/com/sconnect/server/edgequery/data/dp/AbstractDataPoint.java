// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data.dp;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.sconnect.server.common.data.edgequery.DataPoint;

@RequiredArgsConstructor
public abstract class AbstractDataPoint implements DataPoint {

    @Getter
    private final long ts;

    @Override
    public String getStr() {
        throw new RuntimeException(NOT_SUPPORTED);
    }

    @Override
    public long getLong() {
        throw new RuntimeException(NOT_SUPPORTED);
    }

    @Override
    public double getDouble() {
        throw new RuntimeException(NOT_SUPPORTED);
    }

    @Override
    public boolean getBool() {
        throw new RuntimeException(NOT_SUPPORTED);
    }

    @Override
    public String getJson() {
        throw new RuntimeException(NOT_SUPPORTED);
    }

    public String toString() {
        return valueToString();
    }

    @Override
    public int compareTo(DataPoint dataPoint) {
        return StringUtils.compareIgnoreCase(valueToString(), dataPoint.valueToString());
    }

}
