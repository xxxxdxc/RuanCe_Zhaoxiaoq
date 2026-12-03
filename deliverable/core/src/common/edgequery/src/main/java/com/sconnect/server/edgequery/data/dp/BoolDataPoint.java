// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data.dp;

import lombok.Getter;
import com.sconnect.server.common.data.edgequery.DataPoint;
import com.sconnect.server.common.data.kv.DataType;

public class BoolDataPoint extends AbstractDataPoint {

    @Getter
    private final boolean value;

    public BoolDataPoint(long ts, boolean value) {
        super(ts);
        this.value = value;
    }

    @Override
    public DataType getType() {
        return DataType.BOOLEAN;
    }

    @Override
    public boolean getBool() {
        return value;
    }

    @Override
    public String valueToString() {
        return Boolean.toString(value);
    }

    @Override
    public int compareTo(DataPoint dataPoint) {
        if (dataPoint.getType() == DataType.BOOLEAN) {
            return Boolean.compare(value, dataPoint.getBool());
        } else {
            return super.compareTo(dataPoint);
        }
    }
}
