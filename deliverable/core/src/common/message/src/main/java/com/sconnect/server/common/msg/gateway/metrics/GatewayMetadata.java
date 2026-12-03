// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.gateway.metrics;

public record GatewayMetadata(String connector, long receivedTs, long publishedTs) {
}
