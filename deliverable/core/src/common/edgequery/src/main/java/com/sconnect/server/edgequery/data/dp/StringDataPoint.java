// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.data.dp;

import lombok.Getter;
import com.sconnect.server.common.data.edgequery.DataPoint;
import com.sconnect.server.common.data.kv.DataType;
import com.sconnect.common.util.ScStringPool;

public class StringDataPoint extends AbstractDataPoint {

    @Getter
    private final String value;

    public StringDataPoint(long ts, String value) {
        this(ts, value, true);
    }

    public StringDataPoint(long ts, String value, boolean deduplicate) {
        super(ts);
        this.value = deduplicate ? ScStringPool.intern(value) : value;
    }

    @Override
    public boolean getBool() {
        return Boolean.parseBoolean(value);
    }

    @Override
    public double getDouble() {
        return Double.parseDouble(value);
    }

    @Override
    public long getLong() {
        return Long.parseLong(value);
    }

    @Override
    public DataType getType() {
        return DataType.STRING;
    }

    @Override
    public String getStr() {
        return value;
    }

    @Override
    public String valueToString() {
        return value;
    }

}
