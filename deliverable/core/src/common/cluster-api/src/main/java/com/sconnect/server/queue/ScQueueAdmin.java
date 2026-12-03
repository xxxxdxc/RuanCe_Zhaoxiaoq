// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

public interface ScQueueAdmin {

    default void createTopicIfNotExists(String topic) {
        createTopicIfNotExists(topic, null, false);
    }

    void createTopicIfNotExists(String topic, String properties, boolean force);

    void destroy();

    void deleteTopic(String topic);

}
