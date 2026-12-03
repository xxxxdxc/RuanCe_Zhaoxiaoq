// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.mqtt.azure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.annotations.VisibleForTesting;
import io.netty.handler.codec.mqtt.MqttVersion;
import com.sconnect.common.util.AzureIotHubUtil;
import com.sconnect.mqtt.MqttClient;
import com.sconnect.mqtt.MqttClientConfig;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.credentials.CertPemCredentials;
import com.sconnect.rule.engine.credentials.ClientCredentials;
import com.sconnect.rule.engine.credentials.CredentialsType;
import com.sconnect.rule.engine.mqtt.ScMqttNode;
import com.sconnect.rule.engine.mqtt.ScMqttNodeConfiguration;
import com.sconnect.server.common.data.plugin.ComponentClusteringMode;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;

import java.time.Clock;

@RuleNode(
        type = ComponentType.EXTERNAL,
        name = "azure iot hub",
        configClazz = ScAzureIotHubNodeConfiguration.class,
        version = 1,
        clusteringMode = ComponentClusteringMode.SINGLETON,
        nodeDescription = "Publish messages to the Azure IoT Hub",
        nodeDetails = "Will publish message payload to the Azure IoT Hub with QoS <b>AT_LEAST_ONCE</b>.",
        configDirective = "scExternalNodeAzureIotHubConfig",
        hasSecrets = true,
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/external/azure-iot-hub/"
)
public class ScAzureIotHubNode extends ScMqttNode {

    private Clock clock = Clock.systemUTC();

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        super.init(ctx);
        this.mqttNodeConfiguration = ScNodeUtils.convert(configuration, ScMqttNodeConfiguration.class);
        try {
            mqttNodeConfiguration.setPort(8883);
            mqttNodeConfiguration.setCleanSession(true);
            ClientCredentials credentials = mqttNodeConfiguration.getCredentials();
            if (CredentialsType.CERT_PEM == credentials.getType()) {
                CertPemCredentials pemCredentials = (CertPemCredentials) credentials;
                if (pemCredentials.getCaCert() == null || pemCredentials.getCaCert().isEmpty()) {
                    pemCredentials.setCaCert(AzureIotHubUtil.getDefaultCaCert());
                }
            }
            this.mqttClient = initAzureClient(ctx);
        } catch (Exception e) {
            throw new ScNodeException(e);
        }
    }

    protected void prepareMqttClientConfig(MqttClientConfig config) {
        config.setUsername(AzureIotHubUtil.buildUsername(mqttNodeConfiguration.getHost(), config.getClientId()));
        ClientCredentials credentials = mqttNodeConfiguration.getCredentials();
        if (CredentialsType.SAS == credentials.getType()) {
            config.setPassword(AzureIotHubUtil.buildSasToken(mqttNodeConfiguration.getHost(), ((AzureIotHubSasCredentials) credentials).getSasKey(), clock));
        }
    }

    MqttClient initAzureClient(ScContext ctx) throws Exception {
        return initClient(ctx);
    }

    @VisibleForTesting
    void setClock(Clock clock) {
        this.clock = clock;
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        boolean hasChanges = false;
        switch (fromVersion) {
            case 0:
                String protocolVersion = "protocolVersion";
                if (!oldConfiguration.has(protocolVersion)) {
                    hasChanges = true;
                    ((ObjectNode) oldConfiguration).put(protocolVersion, MqttVersion.MQTT_3_1_1.name());
                }
                break;
            default:
                break;
        }
        return new ScPair<>(hasChanges, oldConfiguration);
    }

}
