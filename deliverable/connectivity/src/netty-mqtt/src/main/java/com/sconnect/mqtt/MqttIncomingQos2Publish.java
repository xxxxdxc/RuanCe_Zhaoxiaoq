// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.mqtt;

import io.netty.handler.codec.mqtt.MqttPublishMessage;

final class MqttIncomingQos2Publish {

    private final MqttPublishMessage incomingPublish;

    MqttIncomingQos2Publish(MqttPublishMessage incomingPublish) {
        this.incomingPublish = incomingPublish;
    }

    MqttPublishMessage getIncomingPublish() {
        return incomingPublish;
    }
}
