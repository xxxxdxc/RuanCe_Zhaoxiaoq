// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.service;

import lombok.Data;

import java.util.UUID;

@Data
public class RpcRequestMetadata {
    private final UUID sessionId;
    private final int requestId;
}
