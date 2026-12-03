// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.mqtt.azure;

import io.netty.handler.codec.mqtt.MqttVersion;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.mqtt.ScMqttNodeConfiguration;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScAzureIotHubNodeConfiguration extends ScMqttNodeConfiguration {

    @Override
    public ScAzureIotHubNodeConfiguration defaultConfiguration() {
        ScAzureIotHubNodeConfiguration configuration = new ScAzureIotHubNodeConfiguration();
        configuration.setTopicPattern("devices/<device_id>/messages/events/");
        configuration.setHost("<iot-hub-name>.azure-devices.net");
        configuration.setPort(8883);
        configuration.setConnectTimeoutSec(10);
        configuration.setCleanSession(true);
        configuration.setSsl(true);
        configuration.setProtocolVersion(MqttVersion.MQTT_3_1_1);
        configuration.setCredentials(new AzureIotHubSasCredentials());
        return configuration;
    }

}
