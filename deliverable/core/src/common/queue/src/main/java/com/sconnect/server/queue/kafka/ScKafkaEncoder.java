// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.kafka;

/**
 * Created by ashvayka on 25.09.18.
 */
public interface ScKafkaEncoder<T> {

    byte[] encode(T value);

}
