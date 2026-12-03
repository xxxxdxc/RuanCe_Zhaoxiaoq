// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.limits;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.msg.tools.ScRateLimits;

@RequiredArgsConstructor
public class SimpleTransportRateLimit implements TransportRateLimit {

    private final ScRateLimits rateLimit;
    @Getter
    private final String configuration;

    public SimpleTransportRateLimit(String configuration) {
        this.configuration = configuration;
        this.rateLimit = new ScRateLimits(configuration);
    }

    @Override
    public boolean tryConsume() {
        return rateLimit.tryConsume();
    }

    @Override
    public boolean tryConsume(long number) {
        return number <= 0 || rateLimit.tryConsume(number);
    }
}
