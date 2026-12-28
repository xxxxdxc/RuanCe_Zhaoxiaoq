// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.permission.MergedUserPermissions;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.simulation.SimulationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * S1R-02 r3 新增（QA 冻结，TC-14/TC-15）：run_id 请求级关联断言（AUD-10）。
 *
 * <p>契约依据（S1 r2）：api-contract §3.1「生成时机 = SimulationController 收到请求时
 * 生成一次（在调用 SimulationService.run 之前）」；§2 注记「请求体中出现的任何
 * run_id 字段被忽略」；SAD §2.2/§3.4「随成功/未收敛 200 响应返回并写入运行日志，
 * 内核/服务失败时同一 run_id 仍可见」。S1R-10 §2.6 逐类表：未收敛 200 必含 run_id
 * 且与日志严格相等；非 200 错误响应不承诺返回 run_id（对响应体不作存在性断言）。
 *
 * <p>基线 RED 位置：SimulationController 在 simulationService.run 之后才生成
 * UUID —— 服务/内核失败路径上不存在任何 run_id，失败请求无法与日志关联。
 */
class SimulationControllerRunIdCorrelationTest {

    private static final Pattern UUID_V4 = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    private static final String FAKE_CLIENT_RUN_ID = "00000000-0000-4000-8000-000000000000";

    private static final TenantId TENANT_ID = new TenantId(UUID.randomUUID());
    private static final UserId USER_ID = new UserId(UUID.randomUUID());

    private final ObjectMapper objectMapper = new ObjectMapper();
    private SimulationService simulationService;
    private SimulationController controller;

    private Logger controllerLogger;
    private Level originalLevel;
    private ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> logEvents;

    @BeforeEach
    void setUp() {
        simulationService = mock(SimulationService.class);
        controller = new SimulationController(simulationService);

        controllerLogger = (Logger) LoggerFactory.getLogger(SimulationController.class);
        originalLevel = controllerLogger.getLevel();
        controllerLogger.setLevel(Level.DEBUG);
        logEvents = new ListAppender<>();
        logEvents.start();
        controllerLogger.addAppender(logEvents);

        SecurityUser user = new SecurityUser(USER_ID);
        user.setTenantId(TENANT_ID);
        user.setAuthority(Authority.TENANT_ADMIN);
        user.setEmail("runner@sconnect-demo.invalid");
        user.setCustomerId(new CustomerId(CustomerId.NULL_UUID));
        user.setUserPermissions(new MergedUserPermissions(
                Map.of(Resource.SIMULATION, Set.of(Operation.WRITE)), Map.of()));
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(user, null, Authority.TENANT_ADMIN.name()));
    }

    @AfterEach
    void tearDown() {
        controllerLogger.detachAppender(logEvents);
        controllerLogger.setLevel(originalLevel);
        SecurityContextHolder.clearContext();
    }

    private String capturedLog() {
        return logEvents.list.stream()
                .map(event -> event.getFormattedMessage())
                .collect(Collectors.joining("\n"));
    }

    private JsonNode runBody(String caseId) {
        return objectMapper.createObjectNode().put("case_id", caseId);
    }

    @Test
    void successResponseRunIdEqualsLogLineRunId() throws Exception {
        when(simulationService.run("ieee9_wscc")).thenReturn(objectMapper.readTree(
                "{\"case_id\":\"ieee9_wscc\",\"converged\":true,"
                        + "\"check_node\":{\"bus_id\":5,\"voltage_kv\":336.5379}}"));

        JsonNode response = controller.runSimulation(runBody("ieee9_wscc"));

        String runId = response.get("run_id").asText();
        assertThat(runId).matches(UUID_V4.pattern());
        // 契约 §3.1 日志关联：运行日志行的 run_id 与响应严格相等。
        assertThat(capturedLog()).contains("run_id=" + runId);
    }

    @Test
    void kernelFailureStillEmitsRequestRunIdInLog() throws Exception {
        // 内核/服务失败路径（SconnectException → 5xx）：run_id 已在收到请求时生成，
        // 失败时同一 run_id 必须仍可从日志关联（SAD §3.4；AUD-10 验收口径）。
        // 注意：按 S1R-10 §2.6 规则 1，此处只断言日志关联，不对 5xx 响应体作
        // run_id 存在性/缺席断言（非 200 响应不承诺返回 run_id）。
        when(simulationService.run("ieee9_wscc")).thenThrow(
                new SconnectException("Simulation kernel terminated unexpectedly",
                        SconnectErrorCode.GENERAL));

        assertThatThrownBy(() -> controller.runSimulation(runBody("ieee9_wscc")))
                .isInstanceOf(SconnectException.class)
                .extracting(e -> ((SconnectException) e).getErrorCode())
                .isEqualTo(SconnectErrorCode.GENERAL);

        boolean runIdVisibleInFailureLog = logEvents.list.stream()
                .anyMatch(event -> UUID_V4.matcher(event.getFormattedMessage()).find());
        assertThat(runIdVisibleInFailureLog)
                .as("内核/服务失败路径仍应输出请求级 run_id（SAD §3.4 生成先于服务调用；"
                        + "AUD-10 验收：内核错误时同一 run_id 仍可关联日志）")
                .isTrue();
    }

    @Test
    void nonConvergedResponseContainsRunIdEqualToLogLine() throws Exception {
        // 契约 §3.1 出现范围：未收敛（converged=false）的 200 响应必含 run_id，
        // 且与运行日志行严格相等（SRS §8 异常表：含 run_id）。
        when(simulationService.run("ieee9_wscc")).thenReturn(objectMapper.readTree(
                "{\"case_id\":\"ieee9_wscc\",\"converged\":false,"
                        + "\"error\":\"power flow did not converge\"}"));

        JsonNode response = controller.runSimulation(runBody("ieee9_wscc"));

        String runId = response.get("run_id").asText();
        assertThat(runId).matches(UUID_V4.pattern());
        assertThat(capturedLog()).contains("run_id=" + runId);
    }

    @Test
    void runIdInRequestBodyIsIgnored() throws Exception {
        // 契约 §2 注记：run_id 不接受客户端传入；请求体中的 run_id 被忽略。
        when(simulationService.run("ieee9_wscc")).thenReturn(objectMapper.readTree(
                "{\"case_id\":\"ieee9_wscc\",\"converged\":true,"
                        + "\"check_node\":{\"bus_id\":5,\"voltage_kv\":336.5379}}"));

        var body = (com.fasterxml.jackson.databind.node.ObjectNode) runBody("ieee9_wscc");
        body.put("run_id", FAKE_CLIENT_RUN_ID);

        JsonNode response = controller.runSimulation(body);

        assertThat(response.get("run_id").asText())
                .isNotEqualTo(FAKE_CLIENT_RUN_ID)
                .matches(UUID_V4.pattern());
    }
}
