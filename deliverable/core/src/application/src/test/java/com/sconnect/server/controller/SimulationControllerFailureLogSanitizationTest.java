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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * S1R-13 新增（QA 冻结，TC-N1/D-01/D-02）：失败路径日志脱敏断言。
 *
 * <p>判据出处（S1R-12 缺陷语义清单 §2/§6，RED 基线 feat/s1-delivery-v2 @d254638）：
 * <ul>
 * <li>D-01：失败日志 {@code case={}} 记录了未经 {@code [a-z0-9_]+} 校验的请求原文
 *     （SimulationController:92-93）；AC04 通用脱敏口径（S1R-10 §2.5，AUD-09 判例链）
 *     要求用户可控原文不得入日志，且不得破坏 PBI-004/AC01 的单行判据。</li>
 * <li>D-02：失败日志 {@code error={}} 记录异常 message 原文（含
 *     {@code Unknown simulation case: <输入>} 回显与内核/IO 异常内部细节）。
 *     应然语义：日志记录稳定错误码/类别 + run_id/userRef 等白名单字段。</li>
 * <li>AUD-10 不回退：失败路径日志仍须携带请求级 run_id。</li>
 * </ul>
 *
 * <p>防过度修复守卫（S1R-12 §2.4 已确认安全面，基线即 GREEN，修复不得改动）：
 * <ul>
 * <li>F4：缺失/非字符串分支只记 {@code body.getNodeType()}，不记 body 原文；</li>
 * <li>F6：成功行 {@code case=} 是契约 §5 规定的日志字段（白名单字符集），不得删除或改形。</li>
 * </ul>
 *
 * <p>刻意不起 Spring 上下文（沿用 SimulationControllerPiiMaskingTest 同思路）：
 * 服务以 Mockito 替身注入缺陷形态的异常 message（该 message 形态与
 * SimulationService @d254638 的实际构造逐字一致，见 S1R-12 §2.1 F2/§3.1 F7），
 * 日志断言用 Logback ListAppender 直接挂在控制器 logger 上，毫秒级可复现。
 * 服务侧 message 构造缺陷由 SimulationErrorResponseSafetyTest（TC-N2）独立冻结。
 */
class SimulationControllerFailureLogSanitizationTest {

    /** 探针标记前缀：专用标记串，仓库与环境不会自然出现，避免误命中。 */
    private static final String MARKER = "sconnect-n1-probe";

    /** 非法 case_id 样例矩阵（S1R-12 §6 TC-N1：`<`/空格/CR-LF/超长/邮箱样式/XSS 形态）。 */
    private static final List<String> ILLEGAL_CASE_IDS = List.of(
            "<" + MARKER + ">",
            MARKER + " with space",
            "line-a\r\nCRITICAL: " + MARKER + "-fake-log-line",
            "<script>alert('" + MARKER + "')</script>",
            MARKER + "-" + "0123456789".repeat(30) + "@example.invalid",
            "pii.probe.n1@example.com");

    private static final Pattern RUN_ID_IN_LOG =
            Pattern.compile("run_id=[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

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
    }

    @AfterEach
    void tearDown() {
        controllerLogger.detachAppender(logEvents);
        controllerLogger.setLevel(originalLevel);
        SecurityContextHolder.clearContext();
    }

    private void loginWithSimulationWrite() {
        SecurityUser user = new SecurityUser(USER_ID);
        user.setTenantId(TENANT_ID);
        user.setAuthority(Authority.TENANT_ADMIN);
        user.setEmail("pii.probe.n1@sconnect-demo.invalid");
        user.setCustomerId(new CustomerId(CustomerId.NULL_UUID));
        user.setUserPermissions(new MergedUserPermissions(
                Map.of(Resource.SIMULATION, Set.of(Operation.WRITE)), Map.of()));
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(user, null, Authority.TENANT_ADMIN.name()));
    }

    private String capturedLog() {
        return logEvents.list.stream()
                .map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                .collect(Collectors.joining("\n"));
    }

    private JsonNode runCase(String caseId) throws Exception {
        return controller.runSimulation(objectMapper.createObjectNode().put("case_id", caseId));
    }

    private void stubUnknownCaseFailure(String caseId) throws Exception {
        // 缺陷形态 message 与 SimulationService @d254638 F2 逐字一致（S1R-12 §2.1）。
        when(simulationService.run(caseId))
                .thenThrow(new SconnectException("Unknown simulation case: " + caseId,
                        SconnectErrorCode.ITEM_NOT_FOUND));
    }

    /** TC-N1/D-01+D-02：非法 case_id 失败日志不得含请求原文/异常原文，保持单行，仍带 run_id。 */
    @Test
    void failureLogForIllegalCaseIdsContainsNoRawInputOrExceptionText() throws Exception {
        List<String> violations = new java.util.ArrayList<>();
        for (String probe : ILLEGAL_CASE_IDS) {
            logEvents.list.clear();
            loginWithSimulationWrite();
            stubUnknownCaseFailure(probe);

            assertThatThrownBy(() -> runCase(probe))
                    .isInstanceOf(SconnectException.class)
                    .hasMessageContaining("Unknown simulation case");

            String captured = capturedLog();
            // 证据行必须存在：确认真跑到了失败日志，而不是 logger 静默导致断言空转。
            if (!captured.contains("Simulation run failed")) {
                violations.add("[" + probe + "] 失败日志证据行缺失");
                continue;
            }
            // D-01：case={} 不得出现请求原文（探针串任何片段）。
            if (captured.contains(probe)) {
                violations.add("[" + probe + "] 失败日志含用户输入原文（case={}）");
            }
            if (captured.contains(MARKER)) {
                violations.add("[" + probe + "] 失败日志含探针标记（用户输入片段）");
            }
            // D-02：error={} 不得出现异常 message 原文（Unknown simulation case 回显形态）。
            if (captured.contains("Unknown simulation case")) {
                violations.add("[" + probe + "] 失败日志含异常 message 原文（Unknown simulation case 回显）");
            }
            // 单行判据（PBI-004/AC01）：CR/LF 注入不得破坏一行一运行。
            for (ch.qos.logback.classic.spi.ILoggingEvent event : logEvents.list) {
                String line = event.getFormattedMessage();
                if (line.contains("\r") || line.contains("\n")) {
                    violations.add("[" + probe + "] 日志事件含 CR/LF（单行判据被破坏）: " + line);
                }
            }
            // AUD-10 不回退：失败路径日志仍携带请求级 run_id。
            if (!RUN_ID_IN_LOG.matcher(captured).find()) {
                violations.add("[" + probe + "] 失败日志缺请求级 run_id（AUD-10 关联语义回退）");
            }
        }
        assertThat(violations)
                .as("非法 case_id 失败日志脱敏判据（S1R-12 §6 TC-N1：D-01/D-02；RED 基线 @d254638 "
                        + "SimulationController:92-93 同时记录 case= 原文与 error= 原文）")
                .isEmpty();
    }

    /** TC-N1/D-02（内核形态面）：失败日志不得出现内核/IO 异常 message 原文与异常类名。 */
    @Test
    void failureLogDoesNotLeakKernelExceptionRawText() throws Exception {
        loginWithSimulationWrite();
        // 缺陷形态 message 与 SimulationService @d254638 F7 逐字同构（拼接 IOException 原文）。
        String kernelShapeMessage = "Failed to send the case to the simulation kernel: "
                + "java.io.IOException: " + MARKER + "-pipe-os-text (CreateProcess error=2)";
        when(simulationService.run(anyString()))
                .thenThrow(new SconnectException(kernelShapeMessage, SconnectErrorCode.GENERAL));

        assertThatThrownBy(() -> runCase("ieee9_wscc"))
                .isInstanceOf(SconnectException.class);

        String captured = capturedLog();
        assertThat(captured).contains("Simulation run failed");
        // D-02：异常 message 原文（含异常类名、OS/IO 细节）不得入日志。
        assertThat(captured)
                .as("失败日志 error={} 不得记录异常 message 原文（含 java.io.IOException 类名、"
                        + "OS/IO 消息、内部细节标记；RED 基线 @d254638 SimulationController:92-93）")
                .doesNotContain(kernelShapeMessage)
                .doesNotContain("java.io.IOException")
                .doesNotContain("CreateProcess error=2")
                .doesNotContain(MARKER);
        assertThat(RUN_ID_IN_LOG.matcher(captured).find())
                .as("内核域失败日志仍携带请求级 run_id（AUD-10 不回退）")
                .isTrue();
    }

    /** 防过度修复守卫（F4，基线 GREEN）：缺失/非字符串分支只记 body 节点类型，不记 body 原文。 */
    @Test
    void missingCaseIdRejectionLogKeepsNodeTypeOnlyShape() {
        loginWithSimulationWrite();

        assertThatThrownBy(() -> controller.runSimulation(
                objectMapper.createObjectNode().put("count", 1)))
                .isInstanceOf(SconnectException.class)
                .hasMessageContaining("case_id is required");

        String captured = capturedLog();
        assertThat(captured).contains("Simulation run rejected");
        assertThat(captured).contains("body=OBJECT");
        assertThat(captured)
                .as("缺失分支比照样例（F4）：只记 body.getNodeType()，不得记 body 原文")
                .doesNotContain("\"count\"");
    }

    /** 防过度修复守卫（F6，基线 GREEN）：成功行 case= 是契约 §5 规定字段，不得删除或改形。 */
    @Test
    void successfulRunLogKeepsContractCaseField() throws Exception {
        loginWithSimulationWrite();
        when(simulationService.run("ieee9_wscc")).thenReturn(objectMapper.readTree(
                "{\"case_id\":\"ieee9_wscc\",\"converged\":true,"
                        + "\"check_node\":{\"bus_id\":5,\"voltage_kv\":336.5379,\"unit\":\"kV\"}}"));

        runCase("ieee9_wscc");

        String captured = capturedLog();
        assertThat(captured).contains("Simulation run:");
        assertThat(captured)
                .as("成功行 case= 为契约 §5 规定字段（白名单字符集），修复 D-01 时不得波及")
                .contains("case=ieee9_wscc");
        assertThat(captured).contains("converged=true");
    }
}
