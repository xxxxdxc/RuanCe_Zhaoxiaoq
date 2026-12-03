// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data.dp;

import lombok.Getter;
import com.sconnect.server.common.data.kv.DataType;
import com.sconnect.common.util.ScStringPool;

public class JsonDataPoint extends AbstractDataPoint {

    @Getter
    private final String value;

    public JsonDataPoint(long ts, String value) {
        super(ts);
        this.value = ScStringPool.intern(value);
    }

    @Override
    public DataType getType() {
        return DataType.JSON;
    }

    @Override
    public String getJson() {
        return value;
    }

    @Override
    public String valueToString() {
        return value;
    }

}
