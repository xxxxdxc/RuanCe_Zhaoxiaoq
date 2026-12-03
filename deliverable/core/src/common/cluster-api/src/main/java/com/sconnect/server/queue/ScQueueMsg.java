// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

import java.util.UUID;

public interface ScQueueMsg {

    UUID getKey();

    ScQueueMsgHeaders getHeaders();

    byte[] getData();
}
