// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.limits;

public interface TransportRateLimit {

    String getConfiguration();

    boolean tryConsume();

    boolean tryConsume(long number);

}
