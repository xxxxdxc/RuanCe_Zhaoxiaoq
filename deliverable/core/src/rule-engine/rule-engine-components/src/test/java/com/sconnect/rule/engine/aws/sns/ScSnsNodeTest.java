// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.aws.sns;

import com.amazonaws.ResponseMetadata;
import com.amazonaws.services.sns.AmazonSNS;
import com.amazonaws.services.sns.model.PublishRequest;
import com.amazonaws.services.sns.model.PublishResult;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.sconnect.common.util.ListeningExecutor;
import com.sconnect.common.util.DirectListeningExecutor;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.mock;
import static org.mockito.BDDMockito.never;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class ScSnsNodeTest {

    private final DeviceId DEVICE_ID = new DeviceId(UUID.fromString("fccfdf2e-6a88-4a94-81dd-5cbb557019cf"));
    private final ListeningExecutor executor = DirectListeningExecutor.INSTANCE;

    private ScSnsNode node;
    private ScSnsNodeConfiguration config;

    @Mock
    private ScContext ctxMock;
    @Mock
    private AmazonSNS snsClientMock;
    @Mock
    private PublishResult publishResultMock;
    @Mock
    private ResponseMetadata responseMetadataMock;

    @BeforeEach
    void setUp() {
        node = new ScSnsNode();
        config = new ScSnsNodeConfiguration().defaultConfiguration();
        ReflectionTestUtils.setField(node, "snsClient", snsClientMock);
        ReflectionTestUtils.setField(node, "config", config);
    }

    @Test
    void verifyDefaultConfig() {
        assertThat(config.getTopicArnPattern()).isEqualTo("arn:aws:sns:us-east-1:123456789012:MyNewTopic");
        assertThat(config.getAccessKeyId()).isNull();
        assertThat(config.getSecretAccessKey()).isNull();
        assertThat(config.getRegion()).isEqualTo("us-east-1");
    }

    @ParameterizedTest
    @MethodSource
    void givenForceAckIsTrueAndTopicNamePattern_whenOnMsg_thenEnqueueForTellNext(String topicName, ScMsgMetaData metaData, String data) {
        ReflectionTestUtils.setField(node, "forceAck", true);
        config.setAccessKeyId("accessKeyId");
        config.setSecretAccessKey("secretAccessKey");
        config.setTopicArnPattern(topicName);
        String messageId = "msgId-1d186a16-80c7-44b3-a245-a1fc835f20c7";
        String requestId = "reqId-bef0799b-dde9-4aa0-855b-86bbafaeaf31";

        given(ctxMock.getExternalCallExecutor()).willReturn(executor);
        given(snsClientMock.publish(any(PublishRequest.class))).willReturn(publishResultMock);
        given(publishResultMock.getMessageId()).willReturn(messageId);
        given(publishResultMock.getSdkResponseMetadata()).willReturn(responseMetadataMock);
        given(responseMetadataMock.getRequestId()).willReturn(requestId);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(metaData)
                .data(data)
                .build();
        node.onMsg(ctxMock, msg);

        then(ctxMock).should().ack(msg);
        PublishRequest publishRequest = new PublishRequest()
                .withTopicArn(ScNodeUtils.processPattern(topicName, msg))
                .withMessage(data);
        then(snsClientMock).should().publish(publishRequest);
        ArgumentCaptor<ScMsg> actualMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        then(ctxMock).should().enqueueForTellNext(actualMsgCaptor.capture(), eq(ScNodeConnectionType.SUCCESS));
        ScMsg actualMsg = actualMsgCaptor.getValue();
        assertThat(actualMsg)
                .usingRecursiveComparison()
                .ignoringFields("metaData", "ctx")
                .isEqualTo(msg);
        assertThat(actualMsg.getMetaData().getData())
                .hasFieldOrPropertyWithValue("messageId", messageId)
                .hasFieldOrPropertyWithValue("requestId", requestId);
        verifyNoMoreInteractions(ctxMock, snsClientMock, publishResultMock, responseMetadataMock);
    }

    private static Stream<Arguments> givenForceAckIsTrueAndTopicNamePattern_whenOnMsg_thenEnqueueForTellNext() {
        return Stream.of(
                Arguments.of("arn:aws:sns:us-east-1:123456789012:NewTopic", ScMsgMetaData.EMPTY, ScMsg.EMPTY_JSON_OBJECT),
                Arguments.of("arn:aws:sns:us-east-1:123456789012:$[msgTopicName]", ScMsgMetaData.EMPTY, "{\"msgTopicName\":\"msg-topic-name\"}"),
                Arguments.of("arn:aws:sns:us-east-1:123456789012:${mdTopicName}", new ScMsgMetaData(Map.of("mdTopicName", "md-topic-name")), ScMsg.EMPTY_JSON_OBJECT)
        );
    }

    @Test
    void givenForceAckIsFalseAndErrorOccursDuringProcessingRequest_whenOnMsg_thenTellFailure() {
        ReflectionTestUtils.setField(node, "forceAck", false);
        ListeningExecutor listeningExecutor = mock(ListeningExecutor.class);
        given(ctxMock.getExternalCallExecutor()).willReturn(listeningExecutor);
        String errorMsg = "Something went wrong";
        ListenableFuture<ScMsg> failedFuture = Futures.immediateFailedFuture(new RuntimeException(errorMsg));
        given(listeningExecutor.executeAsync(any(Callable.class))).willReturn(failedFuture);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        node.onMsg(ctxMock, msg);

        then(ctxMock).should(never()).enqueueForTellNext(any(), any(String.class));
        ArgumentCaptor<ScMsg> actualMsgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        ArgumentCaptor<Throwable> throwableCaptor = ArgumentCaptor.forClass(Throwable.class);
        then(ctxMock).should().tellFailure(actualMsgCaptor.capture(), throwableCaptor.capture());
        ScMsg actualMsg = actualMsgCaptor.getValue();
        assertThat(actualMsg)
                .usingRecursiveComparison()
                .ignoringFields("metaData", "ctx")
                .isEqualTo(msg);
        assertThat(actualMsg.getMetaData().getData())
                .hasFieldOrPropertyWithValue("error", RuntimeException.class + ": " + errorMsg);
        assertThat(throwableCaptor.getValue()).isInstanceOf(RuntimeException.class).hasMessage(errorMsg);
        verifyNoMoreInteractions(ctxMock, snsClientMock);
    }

    @Test
    void givenSnsClientIsNotNull_whenDestroy_thenShutdown() {
        node.destroy();
        then(snsClientMock).should().shutdown();
    }

    @Test
    void givenSnsClientIsNull_whenDestroy_thenVerifyNoInteractions() {
        ReflectionTestUtils.setField(node, "snsClient", null);
        node.destroy();
        then(snsClientMock).shouldHaveNoInteractions();
    }
}
