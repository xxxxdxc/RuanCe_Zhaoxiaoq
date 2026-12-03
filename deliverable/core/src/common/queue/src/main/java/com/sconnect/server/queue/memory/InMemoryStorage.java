// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.memory;

import com.sconnect.server.queue.ScQueueMsg;

import java.util.List;

public interface InMemoryStorage {

    void printStats();

    int getLagTotal();

    int getLag(String topic);

    boolean put(String topic, ScQueueMsg msg);

    <T extends ScQueueMsg> List<T> get(String topic) throws InterruptedException;

}
