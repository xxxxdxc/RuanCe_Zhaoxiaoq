// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.aws.lambda;

import com.amazonaws.ResponseMetadata;
import com.amazonaws.handlers.AsyncHandler;
import com.amazonaws.services.lambda.AWSLambdaAsync;
import com.amazonaws.services.lambda.model.AWSLambdaException;
import com.amazonaws.services.lambda.model.InvokeRequest;
import com.amazonaws.services.lambda.model.InvokeResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.rule.RuleNode;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static com.sconnect.rule.engine.aws.lambda.ScAwsLambdaNodeConfiguration.DEFAULT_QUALIFIER;

@ExtendWith(MockitoExtension.class)
public class ScAwsLambdaNodeTest {

    private final DeviceId DEVICE_ID = new DeviceId(UUID.fromString("ddb88645-7379-4a08-a51c-e84a0b4b3d88"));

    private ScAwsLambdaNode node;
    private ScAwsLambdaNodeConfiguration config;

    @Mock
    private ScContext ctx;
    @Mock
    private AWSLambdaAsync clientMock;

    @BeforeEach
    public void setUp() {
        node = new ScAwsLambdaNode();
        config = new ScAwsLambdaNodeConfiguration().defaultConfiguration();
        config.setAccessKey("accessKey");
        config.setSecretKey("secretKey");
        config.setFunctionName("new-function");
    }

    @Test
    public void verifyDefaultConfig() {
        config = new ScAwsLambdaNodeConfiguration().defaultConfiguration();
        assertThat(config.getAccessKey()).isNull();
        assertThat(config.getSecretKey()).isNull();
        assertThat(config.getRegion()).isEqualTo(("us-east-1"));
        assertThat(config.getFunctionName()).isNull();
        assertThat(config.getQualifier()).isEqualTo(DEFAULT_QUALIFIER);
        assertThat(config.getConnectionTimeout()).isEqualTo(10);
        assertThat(config.getRequestTimeout()).isEqualTo(5);
        assertThat(config.isTellFailureIfFuncThrowsExc()).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    public void givenInvalidFunctionName_whenInit_thenThrowsException(String funcName) {
        config.setFunctionName(funcName);
        verifyValidationExceptionOnInit();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    public void givenInvalidAccessKey_whenInit_thenThrowsException(String accessKey) {
        config.setAccessKey(accessKey);
        verifyValidationExceptionOnInit();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    public void givenInvalidSecretAccessKey_whenInit_thenThrowsException(String secretAccessKey) {
        config.setSecretKey(secretAccessKey);
        verifyValidationExceptionOnInit();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    public void givenInvalidRegion_whenInit_thenThrowsException(String region) {
        config.setRegion(region);
        verifyValidationExceptionOnInit();
    }

    @Test
    public void givenInvalidConnectionTimeout_whenInit_thenThrowsException() {
        config.setConnectionTimeout(-100);
        verifyValidationExceptionOnInit();
    }

    @Test
    public void givenInvalidRequestTimeout_whenInit_thenThrowsException() {
        config.setRequestTimeout(-100);
        verifyValidationExceptionOnInit();
    }

    @ParameterizedTest
    @MethodSource
    public void givenRequest_whenOnMsg_thenTellSuccess(String data, ScMsgMetaData metadata, String functionName, String qualifier, String expectedQualifier) {
        init();
        config.setFunctionName(functionName);
        config.setQualifier(qualifier);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(metadata)
                .data(data)
                .build();

        InvokeRequest request = createInvokeRequest(msg);
        String requestIdStr = "a124af57-e7c3-4ebb-83bf-b09ff86eaa23";
        String funcResponsePayload = "{\"statusCode\":200}";

        when(clientMock.invokeAsync(any(), any())).then(invocation -> {
            InvokeResult result = new InvokeResult();
            result.setSdkResponseMetadata(new ResponseMetadata(Map.of(ResponseMetadata.AWS_REQUEST_ID, requestIdStr)));
            result.setPayload(ByteBuffer.wrap(funcResponsePayload.getBytes()));
            AsyncHandler<InvokeRequest, InvokeResult> asyncHandler = invocation.getArgument(1);
            asyncHandler.onSuccess(request, result);
            return null;
        });

        node.onMsg(ctx, msg);

        ArgumentCaptor<InvokeRequest> invokeRequestCaptor = ArgumentCaptor.forClass(InvokeRequest.class);
        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);

        verify(clientMock).invokeAsync(invokeRequestCaptor.capture(), any());
        verify(ctx).tellSuccess(msgCaptor.capture());

        assertThat(invokeRequestCaptor.getValue().getQualifier()).isEqualTo(expectedQualifier);
        ScMsgMetaData resultMsgMetadata = metadata.copy();
        resultMsgMetadata.putValue("requestId", requestIdStr);
        ScMsg resultedMsg = msg.transform()
                .metaData(resultMsgMetadata)
                .data(funcResponsePayload)
                .build();
        assertThat(msgCaptor.getValue()).usingRecursiveComparison()
                .ignoringFields("ctx")
                .isEqualTo(resultedMsg);
    }

    private static Stream<Arguments> givenRequest_whenOnMsg_thenTellSuccess() {
        return Stream.of(
                Arguments.of(ScMsg.EMPTY_JSON_OBJECT, ScMsgMetaData.EMPTY, "functionA", "qualifierA", "qualifierA"),
                Arguments.of(ScMsg.EMPTY_JSON_OBJECT, ScMsgMetaData.EMPTY, "functionA", null, DEFAULT_QUALIFIER),
                Arguments.of("{\"funcNameMsgPattern\": \"functionB\", \"qualifierMsgPattern\": \"qualifierB\"}",
                        ScMsgMetaData.EMPTY, "$[funcNameMsgPattern]", "$[qualifierMsgPattern]", "qualifierB"),
                Arguments.of(ScMsg.EMPTY_JSON_OBJECT,
                        new ScMsgMetaData(
                                Map.of(
                                        "funcNameMdPattern", "functionC",
                                        "qualifierMdPattern", "qualifierC")
                        ), "${funcNameMdPattern}", "${qualifierMdPattern}", "qualifierC")
        );
    }

    @Test
    public void givenExceptionWasThrownInsideFunctionAndTellFailureIfFuncThrowsExcIsTrue_whenOnMsg_thenTellFailure() {
        init();
        config.setTellFailureIfFuncThrowsExc(true);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_ARRAY)
                .build();
        InvokeRequest request = createInvokeRequest(msg);
        String requestIdStr = "a124af57-e7c3-4ebb-83bf-b09ff86eaa23";
        String errorMsg = "Unhandled exception from function";

        when(clientMock.invokeAsync(any(), any())).then(invocation -> {
            InvokeResult result = new InvokeResult();
            result.setPayload(ByteBuffer.wrap(errorMsg.getBytes(StandardCharsets.UTF_8)));
            result.setFunctionError(errorMsg);
            result.setSdkResponseMetadata(new ResponseMetadata(Map.of(ResponseMetadata.AWS_REQUEST_ID, requestIdStr)));
            AsyncHandler<InvokeRequest, InvokeResult> asyncHandler = invocation.getArgument(1);
            asyncHandler.onSuccess(request, result);
            return null;
        });

        node.onMsg(ctx, msg);

        ArgumentCaptor<Throwable> throwableCaptor = ArgumentCaptor.forClass(Throwable.class);
        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);

        verify(clientMock).invokeAsync(eq(request), any());
        verify(ctx).tellFailure(msgCaptor.capture(), throwableCaptor.capture());

        var metadata = Map.of("error", RuntimeException.class + ": " + errorMsg, "requestId", requestIdStr);
        ScMsg resultedMsg = msg.transform()
                .metaData(new ScMsgMetaData(metadata))
                .build();

        assertThat(msgCaptor.getValue()).usingRecursiveComparison()
                .ignoringFields("ctx")
                .isEqualTo(resultedMsg);
        assertThat(throwableCaptor.getValue()).isInstanceOf(RuntimeException.class).hasMessage(errorMsg);
    }

    @Test
    public void givenExceptionWasThrownInsideFunctionAndTellFailureIfFuncThrowsExcIsFalse_whenOnMsg_thenTellSuccess() {
        init();

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        InvokeRequest request = createInvokeRequest(msg);
        String requestIdStr = "e83dfbc4-68d5-441c-8ee9-289959a30d3b";
        String payload = "{\"errorMessage\":\"Something went wrong\",\"errorType\":\"Exception\",\"requestId\":\"" + requestIdStr + "\"}";

        when(clientMock.invokeAsync(any(), any())).then(invocation -> {
            InvokeResult result = new InvokeResult();
            result.setSdkResponseMetadata(new ResponseMetadata(Map.of("AWS_REQUEST_ID", requestIdStr)));
            result.setPayload(ByteBuffer.wrap(payload.getBytes()));
            AsyncHandler<InvokeRequest, InvokeResult> asyncHandler = invocation.getArgument(1);
            asyncHandler.onSuccess(request, result);
            return null;
        });

        node.onMsg(ctx, msg);

        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);

        verify(clientMock).invokeAsync(eq(request), any());
        verify(ctx).tellSuccess(msgCaptor.capture());

        Map<String, String> metadata = Map.of("requestId", requestIdStr);
        ScMsg resultedMsg = msg.transform()
                .metaData(new ScMsgMetaData(metadata))
                .data(payload)
                .build();

        assertThat(msgCaptor.getValue()).usingRecursiveComparison()
                .ignoringFields("ctx")
                .isEqualTo(resultedMsg);
    }

    @Test
    public void givenPayloadFromResultIsNull_whenOnMsg_thenTellFailure() {
        init();

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        InvokeRequest request = createInvokeRequest(msg);
        String requestIdStr = "12bbb074-e2fc-4381-8f28-d4bd235103d5";
        String errorMsg = "Payload from result of AWS Lambda function execution is null.";

        when(clientMock.invokeAsync(any(), any())).then(invocation -> {
            InvokeResult result = new InvokeResult();
            result.setSdkResponseMetadata(new ResponseMetadata(Map.of(ResponseMetadata.AWS_REQUEST_ID, requestIdStr)));
            AsyncHandler<InvokeRequest, InvokeResult> asyncHandler = invocation.getArgument(1);
            asyncHandler.onSuccess(request, result);
            return null;
        });

        node.onMsg(ctx, msg);

        verify(clientMock).invokeAsync(eq(request), any());

        ArgumentCaptor<Throwable> throwableCaptor = ArgumentCaptor.forClass(Throwable.class);
        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);

        verify(ctx).tellFailure(msgCaptor.capture(), throwableCaptor.capture());

        var metadata = Map.of("error", RuntimeException.class + ": " + errorMsg, "requestId", requestIdStr);
        ScMsg resultedMsg = msg.transform()
                .metaData(new ScMsgMetaData(metadata))
                .build();

        assertThat(msgCaptor.getValue()).usingRecursiveComparison()
                .ignoringFields("ctx")
                .isEqualTo(resultedMsg);
        assertThat(throwableCaptor.getValue()).isInstanceOf(RuntimeException.class).hasMessage(errorMsg);
    }

    @Test
    public void givenExceptionWasThrownOnAWS_whenOnMsg_thenTellFailure() {
        init();
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(DEVICE_ID)
                .copyMetaData(ScMsgMetaData.EMPTY)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        InvokeRequest request = createInvokeRequest(msg);

        String errorMsg = "Simulated error";
        when(clientMock.invokeAsync(any(), any())).then(invocation -> {
            AsyncHandler<InvokeRequest, InvokeResult> asyncHandler = invocation.getArgument(1);
            asyncHandler.onError(new AWSLambdaException(errorMsg));
            return null;
        });

        node.onMsg(ctx, msg);

        verify(clientMock).invokeAsync(eq(request), any());
        ArgumentCaptor<Throwable> throwableCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(ctx).tellFailure(eq(msg), throwableCaptor.capture());
        assertThat(throwableCaptor.getValue()).isInstanceOf(AWSLambdaException.class).hasMessageStartingWith(errorMsg);
    }

    private void verifyValidationExceptionOnInit() {
        RuleNode ruleNode = new RuleNode();
        ruleNode.setName("test");
        when(ctx.getSelf()).thenReturn(ruleNode);
        String errorPrefix = "'test' node configuration is invalid: ";
        assertThatThrownBy(() -> node.init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(ScNodeException.class)
                .hasMessageContaining(errorPrefix)
                .extracting(e -> ((ScNodeException) e).isUnrecoverable())
                .isEqualTo(true);
    }

    private void init() {
        ReflectionTestUtils.setField(node, "client", clientMock);
        ReflectionTestUtils.setField(node, "config", config);
    }

    private InvokeRequest createInvokeRequest(ScMsg msg) {
        return new InvokeRequest()
                .withFunctionName(getFunctionName(msg))
                .withPayload(msg.getData())
                .withQualifier(getQualifier(msg));
    }

    private String getQualifier(ScMsg msg) {
        return StringUtils.isBlank(config.getQualifier()) ?
                ScAwsLambdaNodeConfiguration.DEFAULT_QUALIFIER :
                ScNodeUtils.processPattern(config.getQualifier(), msg);
    }

    private String getFunctionName(ScMsg msg) {
        return ScNodeUtils.processPattern(config.getFunctionName(), msg);
    }

}
