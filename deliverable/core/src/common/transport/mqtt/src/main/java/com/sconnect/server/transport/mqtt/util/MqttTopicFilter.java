// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.mqtt.util;

public interface MqttTopicFilter {

    boolean filter(String topic);

}
