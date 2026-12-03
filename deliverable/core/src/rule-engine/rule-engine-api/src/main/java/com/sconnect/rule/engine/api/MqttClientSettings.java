// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api;

public interface MqttClientSettings {

    int getRetransmissionMaxAttempts();

    long getRetransmissionInitialDelayMillis();

    double getRetransmissionJitterFactor();

}
