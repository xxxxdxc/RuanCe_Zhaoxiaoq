// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue.processing;

import com.google.protobuf.GeneratedMessageV3;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

import java.util.UUID;

public record IdMsgPair<T extends GeneratedMessageV3>(UUID uuid, ScProtoQueueMsg<T> msg) {}
