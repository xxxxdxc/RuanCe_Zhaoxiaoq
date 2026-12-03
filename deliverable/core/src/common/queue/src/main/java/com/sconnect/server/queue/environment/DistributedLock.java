// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.environment;

public interface DistributedLock {

    void lock();

    void unlock();

}
