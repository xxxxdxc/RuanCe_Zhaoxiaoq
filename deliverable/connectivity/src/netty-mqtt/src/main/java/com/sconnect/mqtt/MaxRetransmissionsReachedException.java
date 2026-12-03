// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.mqtt;

public class MaxRetransmissionsReachedException extends RuntimeException {

    public MaxRetransmissionsReachedException(String message) {
        super(message);
    }

}
