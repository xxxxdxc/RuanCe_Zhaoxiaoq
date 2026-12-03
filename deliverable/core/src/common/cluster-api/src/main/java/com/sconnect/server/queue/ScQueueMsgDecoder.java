// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

import com.google.protobuf.InvalidProtocolBufferException;

public interface ScQueueMsgDecoder<T extends ScQueueMsg> {

    T decode(ScQueueMsg msg) throws InvalidProtocolBufferException;
}
