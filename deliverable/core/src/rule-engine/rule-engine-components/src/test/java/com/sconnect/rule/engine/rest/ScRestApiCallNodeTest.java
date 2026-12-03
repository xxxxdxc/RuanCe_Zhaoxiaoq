// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.rest;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import org.apache.http.HttpException;
import org.apache.http.HttpRequest;
import org.apache.http.HttpResponse;
import org.apache.http.config.SocketConfig;
import org.apache.http.impl.bootstrap.HttpServer;
import org.apache.http.impl.bootstrap.ServerBootstrap;
import org.apache.http.protocol.HttpContext;
import org.apache.http.protocol.HttpRequestHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import com.sconnect.common.util.DirectListeningExecutor;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.AbstractRuleNodeUpgradeTest;
import com.sconnect.rule.engine.api.ScHttpClientSettings;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.rule.RuleNode;
import com.sconnect.server.common.data.util.KeyValueEntry;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgDataType;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.exception.DataValidationException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@ResourceLock("SsrfProtectionValidator") // to avoid race conditions when modifying SsrfProtectionValidator's static configuration
public class ScRestApiCallNodeTest extends AbstractRuleNodeUpgradeTest {

    static final long TIMEOUT = TimeUnit.SECONDS.toMillis(30);

    @Spy
    private ScRestApiCallNode restNode;

    @Mock
    private ScContext ctx;

    private final EntityId originator = new DeviceId(Uuids.timeBased());
    private final ScMsgMetaData metaData = new ScMsgMetaData();

    private final RuleChainId ruleChainId = new RuleChainId(Uuids.timeBased());
    private final RuleNodeId ruleNodeId = new RuleNodeId(Uuids.timeBased());

    private HttpServer server;

    public void setupServer(String pattern, HttpRequestHandler handler) throws IOException {
        SocketConfig config = SocketConfig.custom().setSoReuseAddress(true).setTcpNoDelay(true).build();
        server = ServerBootstrap.bootstrap()
                .setSocketConfig(config)
                .registerHandler(pattern, handler)
                .create();
        server.start();
    }

    private void initWithConfig(ScRestApiCallNodeConfiguration config) {
        try {
            ScNodeConfiguration nodeConfiguration = new ScNodeConfiguration(JacksonUtil.valueToTree(config));
            restNode = new ScRestApiCallNode();
            restNode.init(ctx, nodeConfiguration);
        } catch (ScNodeException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @BeforeEach
    public void setup() {
        RuleNode ruleNode = new RuleNode();
        ruleNode.setId(ruleNodeId);
        ruleNode.setName("Test REST API call node");
        lenient().when(ctx.getSelf()).thenReturn(ruleNode);
    }

    @AfterEach
    public void teardown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    public void shouldNotAllowNullQueryParamNames() {
        // GIVEN
        var config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setQueryParams(List.of(new KeyValueEntry<>(null, "value")));

        // WHEN-THEN
        assertThatThrownBy(() -> new ScRestApiCallNode().init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(ScNodeException.class)
                .matches(e -> ((ScNodeException) e).isUnrecoverable())
                .rootCause()
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("query parameter names and values must be non-null");
    }

    @Test
    public void shouldNotAllowNullQueryParamValues() {
        // GIVEN
        var config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setQueryParams(List.of(new KeyValueEntry<>("key", null)));

        // WHEN-THEN
        assertThatThrownBy(() -> new ScRestApiCallNode().init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(ScNodeException.class)
                .matches(e -> ((ScNodeException) e).isUnrecoverable())
                .rootCause()
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("query parameter names and values must be non-null");
    }

    @Test
    public void shouldNotAllowNullQueryParamEntries() {
        // GIVEN
        var config = new ScRestApiCallNodeConfiguration().defaultConfiguration();

        var queryParams = new ArrayList<KeyValueEntry<String, String>>();
        queryParams.add(new KeyValueEntry<>("key", "value"));
        queryParams.add(null);
        config.setQueryParams(queryParams);

        // WHEN-THEN
        assertThatThrownBy(() -> new ScRestApiCallNode().init(ctx, new ScNodeConfiguration(JacksonUtil.valueToTree(config))))
                .isInstanceOf(ScNodeException.class)
                .matches(e -> ((ScNodeException) e).isUnrecoverable())
                .rootCause()
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("must not be null");
    }

    @Test
    public void shouldUseNewEncodingForNewNodesByDefault() {
        // GIVEN-WHEN
        var defaultConfig = new ScRestApiCallNodeConfiguration().defaultConfiguration();

        // THEN
        assertEquals(Collections.emptyList(), defaultConfig.getQueryParams());
    }

    @Test
    public void shouldDefaultToOldEncodingForLegacyConfigs() {
        // GIVEN
        String configJson = """
                {
                    "restEndpointUrlPattern": "http://url?param=value",
                    "requestMethod": "GET",
                    "parseToPlainText": false,
                    "ignoreRequestBody": false,
                    "enableProxy": false,
                    "useSystemProxyProperties": false,
                    "proxyHost": null,
                    "proxyPort": 0,
                    "proxyUser": null,
                    "proxyPassword": null,
                    "readTimeoutMs": 0,
                    "maxParallelRequestsCount": 0,
                    "headers": {
                        "Content-Type": "application/json",
                        "X-Authorization": "Bearer eyJhbGciOi...."
                    },
                    "credentials": {
                        "type": "anonymous"
                    },
                    "maxInMemoryBufferSizeInKb": 256
                }""";

        // WHEN
        var config = JacksonUtil.fromString(configJson, ScRestApiCallNodeConfiguration.class);

        // THEN
        assertNull(config.getQueryParams());
    }

    @Test
    public void deleteRequestWithoutBody() throws IOException, InterruptedException {
        final CountDownLatch latch = new CountDownLatch(1);
        final String path = "/path/to/delete";
        setupServer("*", (request, response, _) -> {
            try {
                assertEquals(path, request.getRequestLine().getUri(), "Request path matches");
                assertTrue(request.containsHeader("Foo"), "Custom header included");
                assertEquals("Bar", request.getFirstHeader("Foo").getValue(), "Custom header value");
                response.setStatusCode(200);
                latch.countDown();
            } catch (Exception e) {
                System.out.println("Exception handling request: " + e);
                e.printStackTrace();
                latch.countDown();
            }
        });

        given(ctx.getExternalCallExecutor()).willReturn(DirectListeningExecutor.INSTANCE);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setRequestMethod("DELETE");
        config.setHeaders(Collections.singletonMap("Foo", "Bar"));
        config.setIgnoreRequestBody(true);
        config.setRestEndpointUrlPattern(String.format("http://localhost:%d%s", server.getLocalPort(), path));
        initWithConfig(config);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        restNode.onMsg(ctx, msg);

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Server handled request");

        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        ArgumentCaptor<ScMsgMetaData> metadataCaptor = ArgumentCaptor.forClass(ScMsgMetaData.class);
        ArgumentCaptor<String> dataCaptor = ArgumentCaptor.forClass(String.class);
        verify(ctx, timeout(TIMEOUT)).transformMsg(msgCaptor.capture(), metadataCaptor.capture(), dataCaptor.capture());

        assertNotSame(metaData, metadataCaptor.getValue());
        assertEquals(ScMsg.EMPTY_JSON_OBJECT, dataCaptor.getValue());
    }

    @Test
    public void deleteRequestWithBody() throws IOException, InterruptedException {
        final CountDownLatch latch = new CountDownLatch(1);
        final String path = "/path/to/delete";
        setupServer("*", (request, response, _) -> {
            try {
                assertEquals(path, request.getRequestLine().getUri(), "Request path matches");
                assertTrue(request.containsHeader("Content-Type"), "Content-Type included");
                assertEquals("application/json",
                        request.getFirstHeader("Content-Type").getValue(), "Content-Type value");
                assertTrue(request.containsHeader("Content-Length"), "Content-Length included");
                assertEquals("2",
                        request.getFirstHeader("Content-Length").getValue(), "Content-Length value");
                assertTrue(request.containsHeader("Foo"), "Custom header included");
                assertEquals("Bar", request.getFirstHeader("Foo").getValue(), "Custom header value");
                response.setStatusCode(200);
                latch.countDown();
            } catch (Exception e) {
                System.out.println("Exception handling request: " + e);
                e.printStackTrace();
                latch.countDown();
            }
        });

        given(ctx.getExternalCallExecutor()).willReturn(DirectListeningExecutor.INSTANCE);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setRequestMethod("DELETE");
        config.setHeaders(Collections.singletonMap("Foo", "Bar"));
        config.setIgnoreRequestBody(false);
        config.setRestEndpointUrlPattern(String.format("http://localhost:%d%s", server.getLocalPort(), path));
        initWithConfig(config);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        restNode.onMsg(ctx, msg);

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Server handled request");

        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        ArgumentCaptor<ScMsgMetaData> metadataCaptor = ArgumentCaptor.forClass(ScMsgMetaData.class);
        ArgumentCaptor<String> dataCaptor = ArgumentCaptor.forClass(String.class);
        verify(ctx, timeout(TIMEOUT)).transformMsg(msgCaptor.capture(), metadataCaptor.capture(), dataCaptor.capture());

        assertNotSame(metaData, metadataCaptor.getValue());
        assertEquals(ScMsg.EMPTY_JSON_OBJECT, dataCaptor.getValue());
    }

    @Test
    public void givenForceAckTrue_whenOnMsgAndServerReturns200_thenAckedImmediatelyAndEnqueuedForTellNext() throws IOException {
        final String path = "/path/to/get";
        setupServer("*", new HttpRequestHandler() {
            @Override
            public void handle(HttpRequest request, HttpResponse response, HttpContext context)
                    throws HttpException, IOException {
                response.setStatusCode(200);
            }
        });

        ScMsg transformedMsg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();

        given(ctx.isExternalNodeForceAck()).willReturn(true);
        given(ctx.getExternalCallExecutor()).willReturn(DirectListeningExecutor.INSTANCE);
        given(ctx.transformMsg(any(), any(), any())).willReturn(transformedMsg);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setRequestMethod("GET");
        config.setIgnoreRequestBody(true);
        config.setRestEndpointUrlPattern(String.format("http://localhost:%d%s", server.getLocalPort(), path));
        initWithConfig(config);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        restNode.onMsg(ctx, msg);

        verify(ctx).ack(msg);
        verify(ctx, timeout(TIMEOUT)).enqueueForTellNext(any(), eq(ScNodeConnectionType.SUCCESS));
        verify(ctx, never()).tellSuccess(any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void givenMaxParallelRequestsCountAndBadUrl_whenOnMsg_thenSemaphoreIsReleasedAndFailureReported(boolean forceAck) throws IOException {
        given(ctx.isExternalNodeForceAck()).willReturn(forceAck);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setMaxParallelRequestsCount(1);
        config.setRestEndpointUrlPattern("");
        initWithConfig(config);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        restNode.onMsg(ctx, msg);

        assertThat(restNode.httpClient.getSemaphore().availablePermits()).isEqualTo(1);
        if (forceAck) {
            verify(ctx).enqueueForTellFailure(any(), any(Throwable.class));
        } else {
            verify(ctx).tellFailure(any(), any());
        }
    }

    @Test
    public void givenMaxPendingRequestsExceeded_whenOnMsg_thenFailsImmediatelyAndQueuedRequestFiresAfterSlotOpens() throws IOException, InterruptedException {
        CountDownLatch releaseResponse = new CountDownLatch(1);
        setupServer("*", (request, response, context) -> {
            try {
                releaseResponse.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            response.setStatusCode(200);
        });

        given(ctx.isExternalNodeForceAck()).willReturn(false);
        given(ctx.getExternalCallExecutor()).willReturn(DirectListeningExecutor.INSTANCE);
        // Simulate server-level cap: maxPendingRequests=1 via ScHttpClientSettings
        given(ctx.getScHttpClientSettings()).willReturn(new ScHttpClientSettings() {
            @Override public int getMaxParallelRequests() { return 0; }
            @Override public int getMaxPendingRequests() { return 1; }
            @Override public int getPoolMaxConnections() { return 0; }
        });
        ScMsg transformedMsg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .data(ScMsg.EMPTY_JSON_OBJECT)
                .build();
        given(ctx.transformMsg(any(), any(), any())).willReturn(transformedMsg);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setMaxParallelRequestsCount(1);
        config.setRequestMethod("GET");
        config.setIgnoreRequestBody(true);
        config.setRestEndpointUrlPattern(String.format("http://localhost:%d/path", server.getLocalPort()));
        initWithConfig(config);

        ScMsg msg1 = ScMsg.newMsg().type(ScMsgType.POST_TELEMETRY_REQUEST).originator(originator)
                .copyMetaData(metaData).dataType(ScMsgDataType.JSON).data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId).ruleNodeId(ruleNodeId).build();
        ScMsg msg2 = ScMsg.newMsg().type(ScMsgType.POST_TELEMETRY_REQUEST).originator(originator)
                .copyMetaData(metaData).dataType(ScMsgDataType.JSON).data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId).ruleNodeId(ruleNodeId).build();
        ScMsg msg3 = ScMsg.newMsg().type(ScMsgType.POST_TELEMETRY_REQUEST).originator(originator)
                .copyMetaData(metaData).dataType(ScMsgDataType.JSON).data(ScMsg.EMPTY_JSON_OBJECT)
                .ruleChainId(ruleChainId).ruleNodeId(ruleNodeId).build();

        restNode.onMsg(ctx, msg1);  // fires immediately (semaphore acquired)
        restNode.onMsg(ctx, msg2);  // queues (semaphore exhausted, queue has room)
        restNode.onMsg(ctx, msg3);  // fails immediately (queue full — server-level maxPendingRequests=1)

        verify(ctx, timeout(TIMEOUT)).tellFailure(any(), any());

        releaseResponse.countDown();
        verify(ctx, timeout(TIMEOUT).times(2)).tellSuccess(any());
    }

    @Test
    public void postRequestWithBodyTemplate() throws IOException, InterruptedException {
        final CountDownLatch latch = new CountDownLatch(1);
        final String path = "/api/token";
        final AtomicReference<String> capturedBody = new AtomicReference<>();
        setupServerWithBodyCapture(capturedBody, latch);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setRequestMethod("POST");
        config.setRequestBodyTemplate("{\"grant_type\":\"client_credentials\",\"client_id\":\"${clientId}\",\"value\":\"$[token]\"}");
        config.setRestEndpointUrlPattern(String.format("http://localhost:%d%s", server.getLocalPort(), path));
        initWithConfig(config);

        metaData.putValue("clientId", "my-client-123");
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data("{\"token\":\"abc-xyz\"}")
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        restNode.onMsg(ctx, msg);

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Server handled request");
        assertEquals("{\"grant_type\":\"client_credentials\",\"client_id\":\"my-client-123\",\"value\":\"abc-xyz\"}", capturedBody.get());
    }

    @Test
    public void postRequestWithBodyTemplateAndParseToPlainText() throws IOException, InterruptedException {
        final CountDownLatch latch = new CountDownLatch(1);
        final String path = "/api/text";
        final AtomicReference<String> capturedBody = new AtomicReference<>();
        setupServerWithBodyCapture(capturedBody, latch);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setRequestMethod("POST");
        config.setParseToPlainText(true);
        config.setRequestBodyTemplate("Hello ${name}, your token is $[token]!");
        config.setRestEndpointUrlPattern(String.format("http://localhost:%d%s", server.getLocalPort(), path));
        initWithConfig(config);

        metaData.putValue("name", "World");
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data("{\"token\":\"abc-xyz\"}")
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        restNode.onMsg(ctx, msg);

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Server handled request");
        assertEquals("Hello World, your token is abc-xyz!", capturedBody.get());
    }

    @Test
    public void postRequestWithBodyTemplateEscapesJsonSpecialChars() throws IOException, InterruptedException {
        final CountDownLatch latch = new CountDownLatch(1);
        final String path = "/api/token";
        final AtomicReference<String> capturedBody = new AtomicReference<>();
        setupServerWithBodyCapture(capturedBody, latch);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setRequestMethod("POST");
        config.setRequestBodyTemplate("{\"name\":\"${userName}\",\"desc\":\"$[description]\"}");
        config.setRestEndpointUrlPattern(String.format("http://localhost:%d%s", server.getLocalPort(), path));
        initWithConfig(config);

        metaData.putValue("userName", "John \"Doe\"");
        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data("{\"description\":\"line1\\nline2\"}")
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        restNode.onMsg(ctx, msg);

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Server handled request");
        assertEquals("{\"name\":\"John \\\"Doe\\\"\",\"desc\":\"line1\\nline2\"}", capturedBody.get());
    }

    @Test
    public void postRequestWithEmptyBodyTemplateUsesMessageData() throws IOException, InterruptedException {
        final CountDownLatch latch = new CountDownLatch(1);
        final String path = "/api/data";
        final AtomicReference<String> capturedBody = new AtomicReference<>();
        setupServerWithBodyCapture(capturedBody, latch);

        given(ctx.getExternalCallExecutor()).willReturn(DirectListeningExecutor.INSTANCE);

        ScRestApiCallNodeConfiguration config = new ScRestApiCallNodeConfiguration().defaultConfiguration();
        config.setRequestMethod("POST");
        // requestBodyTemplate is null by default — should use msg.getData()
        config.setRestEndpointUrlPattern(String.format("http://localhost:%d%s", server.getLocalPort(), path));
        initWithConfig(config);

        ScMsg msg = ScMsg.newMsg()
                .type(ScMsgType.POST_TELEMETRY_REQUEST)
                .originator(originator)
                .copyMetaData(metaData)
                .dataType(ScMsgDataType.JSON)
                .data("{\"temperature\":25}")
                .ruleChainId(ruleChainId)
                .ruleNodeId(ruleNodeId)
                .build();
        restNode.onMsg(ctx, msg);

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Server handled request");

        ArgumentCaptor<ScMsg> msgCaptor = ArgumentCaptor.forClass(ScMsg.class);
        ArgumentCaptor<ScMsgMetaData> metadataCaptor = ArgumentCaptor.forClass(ScMsgMetaData.class);
        ArgumentCaptor<String> dataCaptor = ArgumentCaptor.forClass(String.class);
        verify(ctx, timeout(10_000)).transformMsg(msgCaptor.capture(), metadataCaptor.capture(), dataCaptor.capture());
        assertEquals("{\"temperature\":25}", capturedBody.get());
    }

    private void setupServerWithBodyCapture(AtomicReference<String> capturedBody, CountDownLatch latch) throws IOException {
        setupServer("*", (request, response, _) -> {
            try {
                if (request instanceof org.apache.http.HttpEntityEnclosingRequest entityRequest) {
                    InputStream is = entityRequest.getEntity().getContent();
                    capturedBody.set(new String(is.readAllBytes(), StandardCharsets.UTF_8));
                }
                response.setStatusCode(200);
                latch.countDown();
            } catch (Exception e) {
                e.printStackTrace();
                latch.countDown();
            }
        });
    }

    private static Stream<Arguments> givenFromVersionAndConfig_whenUpgrade_thenVerifyHasChangesAndConfig() {
        return Stream.of(
                Arguments.of(0,
                        "{\"restEndpointUrlPattern\":\"http://localhost/api\",\"requestMethod\":\"POST\"," +
                                "\"useSimpleClientHttpFactory\":false,\"ignoreRequestBody\":false,\"enableProxy\":false," +
                                "\"useSystemProxyProperties\":false,\"proxyScheme\":null,\"proxyHost\":null,\"proxyPort\":0," +
                                "\"proxyUser\":null,\"proxyPassword\":null,\"readTimeoutMs\":0,\"maxParallelRequestsCount\":0," +
                                "\"headers\":{\"Content-Type\":\"application/json\"},\"useRedisQueueForMsgPersistence\":false," +
                                "\"trimQueue\":null,\"maxQueueSize\":null,\"credentials\":{\"type\":\"anonymous\"},\"trimDoubleQuotes\":false}",
                        true,
                        "{\"restEndpointUrlPattern\":\"http://localhost/api\",\"requestMethod\": \"POST\"," +
                                "\"parseToPlainText\": false,\"ignoreRequestBody\": false," +
                                "\"enableProxy\": false,\"useSystemProxyProperties\": false,\"proxyHost\": null," +
                                "\"proxyPort\": 0,\"proxyUser\": null,\"proxyPassword\": null,\"readTimeoutMs\": 0," +
                                "\"maxParallelRequestsCount\": 0,\"headers\": {\"Content-Type\": \"application/json\"}," +
                                "\"credentials\": {\"type\": \"anonymous\"}," +
                                "\"maxInMemoryBufferSizeInKb\": 256,\"requestBodyTemplate\": null}"),
                Arguments.of(1,
                        "{\"restEndpointUrlPattern\":\"http://localhost/api\",\"requestMethod\": \"POST\"," +
                                "\"useSimpleClientHttpFactory\": false,\"parseToPlainText\": false,\"ignoreRequestBody\": false," +
                                "\"enableProxy\": false,\"useSystemProxyProperties\": false,\"proxyScheme\": null,\"proxyHost\": null," +
                                "\"proxyPort\": 0,\"proxyUser\": null,\"proxyPassword\": null,\"readTimeoutMs\": 0," +
                                "\"maxParallelRequestsCount\": 0,\"headers\": {\"Content-Type\": \"application/json\"}," +
                                "\"useRedisQueueForMsgPersistence\": false,\"trimQueue\": null,\"maxQueueSize\": null," +
                                "\"credentials\": {\"type\": \"anonymous\"}}",
                        true,
                        "{\"restEndpointUrlPattern\":\"http://localhost/api\",\"requestMethod\": \"POST\"," +
                                "\"parseToPlainText\": false,\"ignoreRequestBody\": false," +
                                "\"enableProxy\": false,\"useSystemProxyProperties\": false,\"proxyHost\": null," +
                                "\"proxyPort\": 0,\"proxyUser\": null,\"proxyPassword\": null,\"readTimeoutMs\": 0," +
                                "\"maxParallelRequestsCount\": 0,\"headers\": {\"Content-Type\": \"application/json\"}," +
                                "\"credentials\": {\"type\": \"anonymous\"}," +
                                "\"maxInMemoryBufferSizeInKb\": 256,\"requestBodyTemplate\": null}"),
                Arguments.of(2,
                        "{\"restEndpointUrlPattern\":\"http://localhost/api\",\"requestMethod\": \"POST\"," +
                                "\"useSimpleClientHttpFactory\": false,\"parseToPlainText\": false,\"ignoreRequestBody\": false," +
                                "\"enableProxy\": false,\"useSystemProxyProperties\": false,\"proxyScheme\": null,\"proxyHost\": null," +
                                "\"proxyPort\": 0,\"proxyUser\": null,\"proxyPassword\": null,\"readTimeoutMs\": 0," +
                                "\"maxParallelRequestsCount\": 0,\"headers\": {\"Content-Type\": \"application/json\"}," +
                                "\"credentials\": {\"type\": \"anonymous\"}}",
                        true,
                        "{\"restEndpointUrlPattern\":\"http://localhost/api\",\"requestMethod\": \"POST\"," +
                                "\"parseToPlainText\": false,\"ignoreRequestBody\": false," +
                                "\"enableProxy\": false,\"useSystemProxyProperties\": false,\"proxyHost\": null," +
                                "\"proxyPort\": 0,\"proxyUser\": null,\"proxyPassword\": null,\"readTimeoutMs\": 0," +
                                "\"maxParallelRequestsCount\": 0,\"headers\": {\"Content-Type\": \"application/json\"}," +
                                "\"credentials\": {\"type\": \"anonymous\"}," +
                                "\"maxInMemoryBufferSizeInKb\": 256,\"requestBodyTemplate\": null}"),
                Arguments.of(3, """
                                {
                                    "restEndpointUrlPattern": "http://localhost/api",
                                    "requestMethod": "POST",
                                    "useSimpleClientHttpFactory": true,
                                    "parseToPlainText": false,
                                    "ignoreRequestBody": false,
                                    "enableProxy": false,
                                    "useSystemProxyProperties": false,
                                    "proxyScheme": null,
                                    "proxyHost": null,
                                    "proxyPort": 0,
                                    "proxyUser": null,
                                    "proxyPassword": null,
                                    "readTimeoutMs": 0,
                                    "maxParallelRequestsCount": 0,
                                    "headers": {
                                        "Content-Type": "application/json"
                                    },
                                    "credentials": {
                                        "type": "anonymous"
                                    },
                                    "maxInMemoryBufferSizeInKb": 256,
                                    "trimQueue": true,
                                    "maxQueueSize": 100,
                                    "trimDoubleQuotes": false,
                                    "useRedisQueueForMsgPersistence": false
                                }""",
                        true, """
                                {
                                    "restEndpointUrlPattern": "http://localhost/api",
                                    "requestMethod": "POST",
                                    "parseToPlainText": false,
                                    "ignoreRequestBody": false,
                                    "enableProxy": false,
                                    "useSystemProxyProperties": false,
                                    "proxyHost": null,
                                    "proxyPort": 0,
                                    "proxyUser": null,
                                    "proxyPassword": null,
                                    "readTimeoutMs": 0,
                                    "maxParallelRequestsCount": 0,
                                    "headers": {
                                        "Content-Type": "application/json"
                                    },
                                    "credentials": {
                                        "type": "anonymous"
                                    },
                                    "requestBodyTemplate": null,
                                    "maxInMemoryBufferSizeInKb": 256
                                }""")
        );
    }

    @Override
    protected ScNode getTestNode() {
        return restNode;
    }

}
