// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * S1R-02 r3 新增（QA 冻结，TC-12/TC-13）：日志/响应 PII 脱敏断言与未授权
 * TENANT_ADMIN 反例（SimulationService.run 调用计数 0）。
 *
 * <p>TC-12（PBI-004/AC04，SRS §7.2；AUD-09）：控制器日志不得出现账号邮箱原文——
 * 对捕获的日志事件断言，任何账号的邮箱（此处用探针标记邮箱）都不得进入运行日志
 * 或拒绝日志；响应体同样不暴露。基线 RED 位置：SimulationController INFO 运行行
 * 与 WARN 拒绝行直接写 {@code currentUser.getEmail()}。
 *
 * <p>TC-13（PBI-001/AC05·SC-09，Q3 已裁决：TENANT_ADMIN 不豁免
 * SIMULATION:WRITE）：无 SIMULATION:WRITE 的 TENANT_ADMIN / CUSTOMER_USER 直连
 * 运行 → 403（AccessDeniedException），且 SimulationService.run 调用计数 = 0
 * （Mockito 零交互即计数为 0 的替身断言）。
 *
 * <p>刻意不起 Spring 上下文（与既有 SimulationControllerTest 同思路）：
 * 日志断言用 Logback ListAppender 直接挂在控制器 logger 上，毫秒级可复现。
 */
class SimulationControllerPiiMaskingTest {

    /** 探针标记邮箱：专用假域，仓库与环境不会自然出现，避免误命中。 */
    private static final String MARKER_EMAIL = "pii.probe.r3@sconnect-demo.invalid";
    private static final String MARKER_LOCAL = "pii.probe.r3";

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

    private void loginWith(Authority authority, boolean withSimulationPermission) {
        SecurityUser user = new SecurityUser(USER_ID);
        user.setTenantId(TENANT_ID);
        user.setAuthority(authority);
        user.setEmail(MARKER_EMAIL);
        user.setCustomerId(new CustomerId(CustomerId.NULL_UUID));
        Map<Resource, Set<Operation>> generic = withSimulationPermission
                ? Map.of(Resource.SIMULATION, Set.of(Operation.WRITE))
                : Map.of();
        user.setUserPermissions(new MergedUserPermissions(generic, Map.of()));
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(user, null, authority.name()));
    }

    private String capturedLog() {
        return logEvents.list.stream()
                .map(event -> event.getFormattedMessage())
                .collect(Collectors.joining("\n"));
    }

    private JsonNode runCase(String caseId) throws Exception {
        return controller.runSimulation(objectMapper.createObjectNode().put("case_id", caseId));
    }

    @Test
    void successfulRunLogDoesNotContainUserEmail() throws Exception {
        loginWith(Authority.TENANT_ADMIN, true);
        when(simulationService.run("ieee9_wscc")).thenReturn(objectMapper.readTree(
                "{\"case_id\":\"ieee9_wscc\",\"converged\":true,"
                        + "\"check_node\":{\"bus_id\":5,\"voltage_kv\":336.5379}}"));

        runCase("ieee9_wscc");

        String captured = capturedLog();
        // 证据行必须存在：确认真跑到了运行日志，而不是 logger 静默导致断言空转。
        assertThat(captured).contains("Simulation run:");
        // TC-12（AUD-09）：日志不得出现账号邮箱原文。
        assertThat(captured).doesNotContain(MARKER_EMAIL);
        assertThat(captured).doesNotContain(MARKER_LOCAL);
    }

    @Test
    void deniedRunLogDoesNotContainUserEmail() {
        loginWith(Authority.CUSTOMER_USER, false);

        assertThatThrownBy(() -> runCase("ieee9_wscc"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("SIMULATION:WRITE");
        verifyNoInteractions(simulationService);

        String captured = capturedLog();
        assertThat(captured).contains("Simulation run denied");
        assertThat(captured).doesNotContain(MARKER_EMAIL);
        assertThat(captured).doesNotContain(MARKER_LOCAL);
    }

    @Test
    void runResponseCarriesNoUserEmail() throws Exception {
        loginWith(Authority.TENANT_ADMIN, true);
        when(simulationService.run("ieee9_wscc")).thenReturn(objectMapper.readTree(
                "{\"case_id\":\"ieee9_wscc\",\"converged\":true,"
                        + "\"check_node\":{\"bus_id\":5,\"voltage_kv\":336.5379}}"));

        JsonNode response = runCase("ieee9_wscc");

        assertThat(response.toString()).doesNotContain(MARKER_EMAIL);
        assertThat(response.toString()).doesNotContain(MARKER_LOCAL);
    }

    @Test
    void tenantAdminWithoutSimulationWriteIsRejectedWithZeroServiceCalls() {
        // Q3 已裁决：TENANT_ADMIN 不豁免 SIMULATION:WRITE，未持有 → 403。
        loginWith(Authority.TENANT_ADMIN, false);

        assertThatThrownBy(() -> runCase("ieee9_wscc"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("SIMULATION:WRITE");
        // AC05 判据的自动化落地：SimulationService.run 调用计数 = 0（零交互）。
        verifyNoInteractions(simulationService);
    }

    @Test
    void customerUserWithoutSimulationWriteIsRejectedWithZeroServiceCalls() {
        loginWith(Authority.CUSTOMER_USER, false);

        assertThatThrownBy(() -> runCase("ieee9_wscc"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("SIMULATION:WRITE");
        verifyNoInteractions(simulationService);
    }
}
