// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.rabbitmq;


import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.MessageProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.common.util.ListeningExecutor;
import com.sconnect.common.util.DirectListeningExecutor;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.mock;
import static org.mockito.BDDMockito.never;
import static org.mockito.BDDMockito.spy;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.times;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willReturn;

@ExtendWith(MockitoExtension.class)
public class ScRabbitMqNodeTest {

    private final String supportedPropertiesStr = String.join(", ",
            "BASIC", "TEXT_PLAIN", "MINIMAL_BASIC", "MINIMAL_PERSISTENT_BASIC", "PERSISTENT_BASIC", "PERSISTENT_TEXT_PLAIN"
    );

    private final DeviceId DEVICE_ID = new DeviceId(UUID.fromString("b3d6f9dd-15cc-4e61-acc0-13197a090406"));
    private final ListeningExecutor executor = DirectListeningExecutor.INSTANCE;

    private ScRabbitMqNode node;
    private ScRabbitMqNodeConfiguration config;

    @Mock
    private ScContext ctxMock;
    @Mock
    private ConnectionFactory factoryMock;
    @Mock
    private Connection connectionMock;
    @Mock
    private Channel channelMock;

    @BeforeEach
    public void setUp() {
        node = spy(new ScRabbitMqNode());
        config = new ScRabbitMqNodeConfiguration().defaultConfiguration();
    }

    @Test
    public void verifyDefaultConfig() {
        assertThat(config.getExchangeNamePattern()).isEqualTo("");
        assertThat(config.getRoutingKeyPattern()).isEqualTo("");
        assertThat(config.getMessageProperties()).isNull();
        assertThat(config.getHost()).isNull();
        assertThat(config.getPort()).isEqualTo(ConnectionFactory.DEFAULT_AMQP_PORT);
        assertThat(config.getVirtualHost()).isEqualTo(ConnectionFactory.DEFAULT_VHOST);
        assertThat(config.getUsername()).isEqualTo(ConnectionFactory.DEFAULT_USER);
        assertThat(config.getPassword()).isEqualTo(ConnectionFactory.DEFAULT_PASS);
        assertThat(config.isAutomaticRecoveryEnabled()).isFalse();
        assertThat(config.getConnectionTimeout()).isEqualTo(ConnectionFactory.DEFAULT_CONNECTION_TIMEOUT);
        assertThat(config.getHandshakeTimeout()).isEqualTo(ConnectionFactory.DEFAULT_HANDSHAKE_TIMEOUT);
        assertThat(config.getClientProperties()).isEqualTo(Collections.emptyMap());
    }

    @Test
    public void verifyGetConnectionFactoryMethod() {
        ReflectionTestUtils.setField(node, "config", config);

        ConnectionFactory connectionFactory = node.getConnectionFactory();
        assertThat(connectionFactory).isNotNull();
        assertThat(connectionFactory.getHost()).isEqualTo(config.getHost());
        assertThat(connectionFactory.getPort()).isEqualTo(config.getPort());
        assertThat(connectionFactory.getVirtualHost()).isEqualTo(config.getVirtualHost());
        assertThat(connectionFactory.getUsername()).isEqualTo(config.getUsername());
        assertThat(connectionFactory.getPassword()).isEqualTo(config.getPassword());
        assertThat(connectionFactory.isAutomaticRecoveryEnabled()).isEqualTo(config.isAutomaticRecoveryEnabled());
        assertThat(connectionFactory.getConnectionTimeout()).isEqualTo(config.getConnectionTimeout());
        assertThat(connectionFactory.getHandshakeTimeout()).isEqualTo(config.getHandshakeTimeout());
        Map<String, Object> expectedClientProperties = new ConnectionFactory().getClientProperties();
        expectedClientProperties.putAll(config.getClientProperties());
        assertThat(connectionFactory.getClientProperties()).isEqualTo(expectedClientProperties);
    }

    @ParameterizedTest
    @MethodSource
    public void givenForceAckIsTrueAndExchangeNameAndRoutingKeyPatternsAndBasicProperties_whenOnMsg_thenPublishMsgAndEnqueueForTellNext(
            String exchangeNamePattern, String routingKeyPattern, String basicProperties, ScMsgMetaData metaData, String data
    ) throws Exception {
        config.setExchangeNamePattern(exchangeNamePattern);
        config.setRoutingKeyPattern(routingKeyPattern);
        config.setMessageProperties(basicProperties);

        given(ctxMock.isExternalNodeForceAck()).willReturn(true);
        mockOnInit();
        given(ctxMock.getExternalCallExecutor()).willReturn(executor);

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(metaData)
                .data(data)
                .build();
        node.onMsg(ctxMock, msg);

        then(ctxMock).should().ack(msg);
        String exchangeName = ScNodeUtils.processPattern(exchangeNamePattern, msg);
        String routingKey = ScNodeUtils.processPattern(routingKeyPattern, msg);
        AMQP.BasicProperties properties = StringUtils.isNotEmpty(basicProperties) ? ScRabbitMqNode.convert(basicProperties) : null;
        then(channelMock).should().basicPublish(exchangeName, routingKey, properties, data.getBytes(StandardCharsets.UTF_8));
        ArgumentCaptor<ScMsg> actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().enqueueForTellNext(actualMsg.capture(), eq(ScNodeConnectionType.SUCCESS));
        assertThat(actualMsg.getValue()).usingRecursiveComparison().ignoringFields("ctx").isEqualTo(msg);
    }

    private static Stream<Arguments> givenForceAckIsTrueAndExchangeNameAndRoutingKeyPatternsAndBasicProperties_whenOnMsg_thenPublishMsgAndEnqueueForTellNext() {
        return Stream.of(
                Arguments.of("topic_logs", "kern.critical", "", ScMsgMetaData.EMPTY, ScMsg.EMPTY_JSON_OBJECT),
                Arguments.of("${mdExchangeName}", "${mdRoutingKey}", "BASIC",
                        new ScMsgMetaData(Map.of("mdExchangeName", "md_topic_logs", "mdRoutingKey", "md.kern.critical")),
                        ScMsg.EMPTY_JSON_OBJECT),
                Arguments.of("$[msgExchangeName]", "$[msgRoutingKey]", "MINIMAL_PERSISTENT_BASIC",
                        ScMsgMetaData.EMPTY, "{\"msgExchangeName\":\"msg_topic_logs\",\"msgRoutingKey\":\"msg.kern.critical\"}")
        );
    }

    @Test
    public void givenForceAckIsFalseAndExchangeNameAndRoutingKeyPatternsAndBasicProperties_whenOnMsg_thenPublishMsgAndTellSuccess() throws Exception {
        given(ctxMock.isExternalNodeForceAck()).willReturn(false);
        mockOnInit();
        given(ctxMock.getExternalCallExecutor()).willReturn(executor);

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        node.onMsg(ctxMock, msg);

        then(ctxMock).should(never()).ack(any(ScMsg.class));
        then(channelMock).should().basicPublish("", "", null, msg.getData().getBytes(StandardCharsets.UTF_8));
        ArgumentCaptor<ScMsg> actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().tellSuccess(actualMsg.capture());
        assertThat(actualMsg.getValue()).usingRecursiveComparison().ignoringFields("ctx").isEqualTo(msg);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void givenForceAckAndErrorOccursDuringPublishing_whenOnMsg_thenVerifyTellFailure(boolean forceAck) throws Exception {
        given(ctxMock.isExternalNodeForceAck()).willReturn(forceAck);
        mockOnInit();
        ListeningExecutor listeningExecutor = mock(ListeningExecutor.class);
        given(ctxMock.getExternalCallExecutor()).willReturn(listeningExecutor);
        String errorMsg = "Something went wrong";
        ListenableFuture<ScMsg> failedFuture = Futures.immediateFailedFuture(new RuntimeException(errorMsg));
        willReturn(failedFuture).given(listeningExecutor).executeAsync(any(Callable.class));

        node.init(ctxMock, new ScNodeConfiguration(JacksonUtil.valueToTree(config)));
        ScMsgMetaData metaData = new ScMsgMetaData();
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(metaData)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        node.onMsg(ctxMock, msg);

        then(ctxMock).should(forceAck ? times(1) : never()).ack(any(ScMsg.class));
        ArgumentCaptor<ScMsg> actualMsg = ArgumentCaptor.forClass(ScMsg.class);
        ArgumentCaptor<Throwable> throwable = ArgumentCaptor.forClass(Throwable.class);
        Runnable verifyTellFailure = forceAck ?
                () -> then(ctxMock).should().enqueueForTellFailure(actualMsg.capture(), throwable.capture()) :
                () -> then(ctxMock).should().tellFailure(actualMsg.capture(), throwable.capture());
        verifyTellFailure.run();
        metaData.putValue("error", RuntimeException.class + ": " + errorMsg);
        ScMsg expectedMsg = msg.transform()
                .metaData(metaData)
                .build();
        assertThat(actualMsg.getValue()).usingRecursiveComparison().ignoringFields("ctx").isEqualTo(expectedMsg);
        assertThat(throwable.getValue()).isInstanceOf(RuntimeException.class).hasMessage(errorMsg);
    }

    @ParameterizedTest
    @MethodSource
    public void givenAMQPBasicPropertiesName_whenConvert_thenReturnAMQPBasicProperties(String name, AMQP.BasicProperties expectedBasicProperties) throws ScNodeException {
        AMQP.BasicProperties actualBasicProperties = ScRabbitMqNode.convert(name);
        assertThat(actualBasicProperties).isEqualTo(expectedBasicProperties);
    }

    private static Stream<Arguments> givenAMQPBasicPropertiesName_whenConvert_thenReturnAMQPBasicProperties() {
        return Stream.of(
                Arguments.of("BASIC", MessageProperties.BASIC),
                Arguments.of("TEXT_PLAIN", MessageProperties.TEXT_PLAIN),
                Arguments.of("MINIMAL_BASIC", MessageProperties.MINIMAL_BASIC),
                Arguments.of("MINIMAL_PERSISTENT_BASIC", MessageProperties.MINIMAL_PERSISTENT_BASIC),
                Arguments.of("PERSISTENT_BASIC", MessageProperties.PERSISTENT_BASIC),
                Arguments.of("PERSISTENT_TEXT_PLAIN", MessageProperties.PERSISTENT_TEXT_PLAIN)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Basic", "TEXT_plain", "minimal basic", "", "    "})
    public void givenUndefinedProperties_whenConvert_thenThrowsException(String name) {
        assertThatThrownBy(() -> ScRabbitMqNode.convert(name))
                .isInstanceOf(ScNodeException.class)
                .hasMessage("Undefined message properties type '" + name +
                        "'! Only " + supportedPropertiesStr + " message properties types are supported!");
    }

    @Test
    public void givenConnection_whenDestroy_thenShouldClose() throws IOException {
        ReflectionTestUtils.setField(node, "connection", connectionMock);
        node.destroy();
        then(connectionMock).should().close();
    }

    @Test
    public void givenConnectionIsNull_whenDestroy_thenVerifyNoInteractions() {
        node.destroy();
        then(connectionMock).shouldHaveNoInteractions();
    }

    private void mockOnInit() throws IOException, TimeoutException {
        willAnswer(invocation -> factoryMock).given(node).getConnectionFactory();
        given(factoryMock.newConnection()).willReturn(connectionMock);
        given(connectionMock.createChannel()).willReturn(channelMock);
    }

}
