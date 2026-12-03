// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.kafka;

import com.sconnect.server.queue.ScQueueMsg;

import java.io.IOException;

/**
 * Created by ashvayka on 25.09.18.
 */
public interface ScKafkaDecoder<T> {

    T decode(ScQueueMsg msg) throws IOException;

}
