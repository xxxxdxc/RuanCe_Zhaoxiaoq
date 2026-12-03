// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.exception;

public class SconnectKafkaClientError extends Error {

    public SconnectKafkaClientError(String message) {
        super(message);
    }
}
