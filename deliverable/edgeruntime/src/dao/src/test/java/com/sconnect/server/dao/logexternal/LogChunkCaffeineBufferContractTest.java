// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.logexternal;

import com.sconnect.server.cache.logexternal.LogChunkBuffer;
import com.sconnect.server.cache.logexternal.LogChunkCaffeineBuffer;

public class LogChunkCaffeineBufferContractTest extends AbstractLogChunkBufferContractTest {

    private final LogChunkBuffer buffer = new LogChunkCaffeineBuffer(900, MAX_CHUNKS_PER_UNIT, 64 * 1024 * 1024);

    @Override
    protected LogChunkBuffer buffer() {
        return buffer;
    }
}
