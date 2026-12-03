// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.stats;

public interface Counter {

    int getAndClear();

    void increment();
}
