// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.mqtt;

import io.netty.handler.codec.mqtt.MqttVersion;
import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.credentials.AnonymousCredentials;
import com.sconnect.rule.engine.credentials.ClientCredentials;

@Data
public class ScMqttNodeConfiguration implements NodeConfiguration<ScMqttNodeConfiguration> {

    private String topicPattern;
    private String host;
    private int port;
    private int connectTimeoutSec;
    private String clientId;
    private boolean appendClientIdSuffix;
    private boolean retainedMessage;
    private boolean cleanSession;
    private boolean ssl;
    private boolean parseToPlainText;
    private MqttVersion protocolVersion;
    private ClientCredentials credentials;

    @Override
    public ScMqttNodeConfiguration defaultConfiguration() {
        ScMqttNodeConfiguration configuration = new ScMqttNodeConfiguration();
        configuration.setTopicPattern("my-topic");
        configuration.setPort(1883);
        configuration.setConnectTimeoutSec(10);
        configuration.setCleanSession(true);
        configuration.setSsl(false);
        configuration.setRetainedMessage(false);
        configuration.setParseToPlainText(false);
        configuration.setProtocolVersion(MqttVersion.MQTT_3_1_1);
        configuration.setCredentials(new AnonymousCredentials());
        return configuration;
    }

}
