// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.mqtt;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.mqtt.MqttQoS;
import io.netty.handler.codec.mqtt.MqttVersion;
import io.netty.handler.ssl.SslContext;
import io.netty.util.concurrent.Promise;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.mqtt.MqttClient;
import com.sconnect.mqtt.MqttClientConfig;
import com.sconnect.mqtt.MqttConnectResult;
import com.sconnect.rule.engine.api.MqttClientSettings;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.credentials.BasicCredentials;
import com.sconnect.rule.engine.credentials.ClientCredentials;
import com.sconnect.rule.engine.credentials.CredentialsType;
import com.sconnect.rule.engine.external.ScAbstractExternalNode;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.plugin.ComponentClusteringMode;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import javax.net.ssl.SSLException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@RuleNode(
        type = ComponentType.EXTERNAL,
        name = "mqtt",
        configClazz = ScMqttNodeConfiguration.class,
        version = 2,
        clusteringMode = ComponentClusteringMode.USER_PREFERENCE,
        nodeDescription = "Publish messages to the MQTT broker",
        nodeDetails = "Will publish message payload to the MQTT broker with QoS <b>AT_LEAST_ONCE</b>.",
        configDirective = "scExternalNodeMqttConfig",
        icon = "call_split",
        hasSecrets = true,
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/external/mqtt/"
)
public class ScMqttNode extends ScAbstractExternalNode {

    private static final int MQTT_3_MAX_CLIENT_ID_LENGTH = 23;
    private static final int MQTT_5_MAX_CLIENT_ID_LENGTH = 256;

    protected ScMqttNodeConfiguration mqttNodeConfiguration;
    protected MqttClient mqttClient;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        super.init(ctx);
        this.mqttNodeConfiguration = ScNodeUtils.convert(configuration, ScMqttNodeConfiguration.class);
        try {
            this.mqttClient = initClient(ctx);
        } catch (ScNodeException e) {
            throw e;
        } catch (Exception e) {
            throw new ScNodeException(e);
        }
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        String topic = ScNodeUtils.processPattern(mqttNodeConfiguration.getTopicPattern(), msg);
        var scMsg = ackIfNeeded(ctx, msg);
        this.mqttClient.publish(topic, Unpooled.wrappedBuffer(getData(scMsg, mqttNodeConfiguration.isParseToPlainText()).getBytes(StandardCharsets.UTF_8)),
                        MqttQoS.AT_LEAST_ONCE, mqttNodeConfiguration.isRetainedMessage())
                .addListener(future -> {
                            if (future.isSuccess()) {
                                tellSuccess(ctx, scMsg);
                            } else {
                                tellFailure(ctx, processException(scMsg, future.cause()), future.cause());
                            }
                        }
                );
    }

    private ScMsg processException(ScMsg origMsg, Throwable e) {
        ScMsgMetaData metaData = origMsg.getMetaData().copy();
        metaData.putValue("error", e.getClass() + ": " + e.getMessage());
        return origMsg.transform()
                .metaData(metaData)
                .build();
    }

    @Override
    public void destroy() {
        if (mqttClient != null) {
            mqttClient.disconnect();
        }
    }

    String getOwnerId(ScContext ctx) {
        return "Tenant[" + ctx.getTenantId().getId() + "]RuleNode[" + ctx.getSelf().getId().getId() + "]";
    }

    protected MqttClient initClient(ScContext ctx) throws Exception {
        MqttClientConfig config = new MqttClientConfig(getSslContext());
        config.setOwnerId(getOwnerId(ctx));
        if (!StringUtils.isEmpty(mqttNodeConfiguration.getClientId())) {
            config.setClientId(getClientId(ctx));
        }
        config.setCleanSession(mqttNodeConfiguration.isCleanSession());
        config.setProtocolVersion(mqttNodeConfiguration.getProtocolVersion());

        MqttClientSettings mqttClientSettings = ctx.getMqttClientSettings();
        config.setRetransmissionConfig(new MqttClientConfig.RetransmissionConfig(
                mqttClientSettings.getRetransmissionMaxAttempts(),
                mqttClientSettings.getRetransmissionInitialDelayMillis(),
                mqttClientSettings.getRetransmissionJitterFactor()
        ));

        prepareMqttClientConfig(config);
        MqttClient client = getMqttClient(ctx, config);
        client.setEventLoop(ctx.getSharedEventLoop());
        Promise<MqttConnectResult> connectFuture = client.connect(mqttNodeConfiguration.getHost(), mqttNodeConfiguration.getPort());
        MqttConnectResult result;
        try {
            result = connectFuture.get(mqttNodeConfiguration.getConnectTimeoutSec(), TimeUnit.SECONDS);
        } catch (TimeoutException ex) {
            connectFuture.cancel(true);
            client.disconnect();
            String hostPort = mqttNodeConfiguration.getHost() + ":" + mqttNodeConfiguration.getPort();
            throw new RuntimeException(String.format("Failed to connect to MQTT broker at %s.", hostPort));
        }
        if (!result.isSuccess()) {
            connectFuture.cancel(true);
            client.disconnect();
            String hostPort = mqttNodeConfiguration.getHost() + ":" + mqttNodeConfiguration.getPort();
            throw new RuntimeException(String.format("Failed to connect to MQTT broker at %s. Result code is: %s", hostPort, result.getReturnCode()));
        }
        return client;
    }

    private String getClientId(ScContext ctx) throws ScNodeException {
        String clientId = mqttNodeConfiguration.isAppendClientIdSuffix() ?
                mqttNodeConfiguration.getClientId() + "_" + ctx.getServiceId() :
                mqttNodeConfiguration.getClientId();
        int maxLength = mqttNodeConfiguration.getProtocolVersion() == MqttVersion.MQTT_3_1 ? MQTT_3_MAX_CLIENT_ID_LENGTH : MQTT_5_MAX_CLIENT_ID_LENGTH;
        if (clientId.length() > maxLength) {
            throw new ScNodeException("The length of Client ID cannot be longer than " + maxLength + ", but current length is " + clientId.length() + ".", true);
        }
        return clientId;
    }

    MqttClient getMqttClient(ScContext ctx, MqttClientConfig config) {
        return MqttClient.create(config, null, ctx.getExternalCallExecutor());
    }

    protected void prepareMqttClientConfig(MqttClientConfig config) {
        ClientCredentials credentials = mqttNodeConfiguration.getCredentials();
        if (credentials.getType() == CredentialsType.BASIC) {
            BasicCredentials basicCredentials = (BasicCredentials) credentials;
            config.setUsername(basicCredentials.getUsername());
            config.setPassword(basicCredentials.getPassword());
        }
    }

    private SslContext getSslContext() throws SSLException {
        return mqttNodeConfiguration.isSsl() ? mqttNodeConfiguration.getCredentials().initSslContext() : null;
    }

    private String getData(ScMsg scMsg, boolean parseToPlainText) {
        if (parseToPlainText) {
            return JacksonUtil.toPlainText(scMsg.getData());
        }
        return scMsg.getData();
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        boolean hasChanges = false;
        switch (fromVersion) {
            case 0:
                String parseToPlainText = "parseToPlainText";
                if (!oldConfiguration.has(parseToPlainText)) {
                    hasChanges = true;
                    ((ObjectNode) oldConfiguration).put(parseToPlainText, false);
                }
            case 1:
                String protocolVersion = "protocolVersion";
                if (!oldConfiguration.has(protocolVersion)) {
                    hasChanges = true;
                    ((ObjectNode) oldConfiguration).put(protocolVersion, MqttVersion.MQTT_3_1.name());
                }
                break;
            default:
                break;
        }
        return new ScPair<>(hasChanges, oldConfiguration);
    }

}
