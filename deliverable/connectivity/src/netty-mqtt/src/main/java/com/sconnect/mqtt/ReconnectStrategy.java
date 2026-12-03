// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.mqtt;

@FunctionalInterface
public interface ReconnectStrategy {
    long getNextReconnectDelay();
}
