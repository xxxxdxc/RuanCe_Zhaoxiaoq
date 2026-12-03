// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data.dp;

import lombok.Getter;
import lombok.SneakyThrows;
import com.sconnect.common.util.ScBytePool;
import com.sconnect.server.common.data.kv.DataType;

import java.util.function.Function;

public class CompressedStringDataPoint extends AbstractDataPoint {

    @Getter
    private final byte[] compressedValue;

    protected final Function<byte[], String> uncompressor;

    @SneakyThrows
    public CompressedStringDataPoint(long ts, byte[] compressedValue, Function<byte[], String> uncompressor) {
        super(ts);
        this.compressedValue = ScBytePool.intern(compressedValue);
        this.uncompressor = uncompressor;
    }

    @Override
    public DataType getType() {
        return DataType.STRING;
    }

    @SneakyThrows
    @Override
    public String getStr() {
        return uncompressor.apply(compressedValue);
    }

    @Override
    public String valueToString() {
        return getStr();
    }

}
