// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 参数校验与权限拒绝的单元测试。
 *
 * <p>刻意不起 Spring 上下文：这几条断言只关心"请求形状不对时返回 400"和
 * "没有 SIMULATION:WRITE 时返回 403"，用 mock 足够，跑起来是毫秒级。
 * 真实的端到端行为（含内核计算、真实 token）在本地用 curl 验证过。
 */
class SimulationControllerTest {

    private static final TenantId TENANT_ID = new TenantId(UUID.randomUUID());
    private static final UserId USER_ID = new UserId(UUID.randomUUID());

    private final ObjectMapper objectMapper = new ObjectMapper();
    private SimulationService simulationService;
    private SimulationController controller;

    @BeforeEach
    void setUp() {
        simulationService = mock(SimulationService.class);
        controller = new SimulationController(simulationService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void loginWith(boolean withSimulationPermission) {
        SecurityUser user = new SecurityUser(USER_ID);
        user.setTenantId(TENANT_ID);
        user.setAuthority(Authority.TENANT_ADMIN);
        user.setEmail("tester@example.org");
        user.setCustomerId(new CustomerId(CustomerId.NULL_UUID));
        Map<Resource, Set<Operation>> generic = withSimulationPermission
                ? Map.of(Resource.SIMULATION, Set.of(Operation.WRITE))
                : Map.of();
        user.setUserPermissions(new MergedUserPermissions(generic, Map.of()));
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(user, null, "TENANT_ADMIN"));
    }

    @Test
    void rejectsMissingCaseId() {
        loginWith(true);
        assertThatThrownBy(() -> controller.runSimulation(objectMapper.createObjectNode()))
                .isInstanceOf(SconnectException.class)
                .hasMessageContaining("case_id is required")
                .extracting(e -> ((SconnectException) e).getErrorCode())
                .isEqualTo(SconnectErrorCode.BAD_REQUEST_PARAMS);
        verifyNoInteractions(simulationService);
    }

    @Test
    void rejectsNonStringCaseId() {
        loginWith(true);
        var body = objectMapper.createObjectNode();
        body.put("case_id", 123);
        assertThatThrownBy(() -> controller.runSimulation(body))
                .isInstanceOf(SconnectException.class)
                .hasMessageContaining("case_id is required")
                .extracting(e -> ((SconnectException) e).getErrorCode())
                .isEqualTo(SconnectErrorCode.BAD_REQUEST_PARAMS);
        verifyNoInteractions(simulationService);
    }

    @Test
    void rejectsNonObjectBody() throws Exception {
        loginWith(true);
        JsonNode arrayBody = objectMapper.readTree("[]");
        assertThatThrownBy(() -> controller.runSimulation(arrayBody))
                .isInstanceOf(SconnectException.class)
                .hasMessageContaining("case_id is required")
                .extracting(e -> ((SconnectException) e).getErrorCode())
                .isEqualTo(SconnectErrorCode.BAD_REQUEST_PARAMS);
        verifyNoInteractions(simulationService);
    }

    @Test
    void rejectsNullBody() {
        loginWith(true);
        assertThatThrownBy(() -> controller.runSimulation(null))
                .isInstanceOf(SconnectException.class)
                .hasMessageContaining("case_id is required")
                .extracting(e -> ((SconnectException) e).getErrorCode())
                .isEqualTo(SconnectErrorCode.BAD_REQUEST_PARAMS);
        verifyNoInteractions(simulationService);
    }

    @Test
    void deniesWithoutSimulationPermission() {
        loginWith(false);
        var body = objectMapper.createObjectNode().put("case_id", "ieee9_wscc");
        assertThatThrownBy(() -> controller.runSimulation(body))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("SIMULATION:WRITE");
        verifyNoInteractions(simulationService);
    }

    @Test
    void handsValidRequestToTheKernel() throws Exception {
        loginWith(true);
        JsonNode kernelResult = objectMapper.readTree("{\"converged\":true}");
        when(simulationService.run("ieee9_wscc")).thenReturn(kernelResult);

        JsonNode actual = controller.runSimulation(
                objectMapper.createObjectNode().put("case_id", "ieee9_wscc"));

        // 断言"内核被正确调用"而不是"返回了 mock 里的数字"——后者恒真，测不出任何东西。
        verify(simulationService).run("ieee9_wscc");
        assertThat(actual).isSameAs(kernelResult);
    }

    /**
     * S1 r2 Q4（PBI-004/AC01/AC03）：控制器为每次运行生成唯一 run_id 并随响应返回
     * （含未收敛响应），elapsed_ms 一并透出；两者均为加性字段，失败语义不变。
     */
    @Test
    void injectsUniqueRunIdAndElapsedMsIntoEveryResponse() throws Exception {
        loginWith(true);
        // 每次调用返回新节点：真实内核每次解析出独立输出，控制器按节点就地注入。
        when(simulationService.run("ieee9_wscc")).thenAnswer(inv -> objectMapper.readTree(
                "{\"converged\":false,\"error\":\"power flow did not converge\"}"));

        JsonNode first = controller.runSimulation(
                objectMapper.createObjectNode().put("case_id", "ieee9_wscc"));

        assertThat(first.path("converged").asBoolean()).isFalse();
        assertThat(first.path("error").asText()).isEqualTo("power flow did not converge");
        assertThat(first.path("run_id").asText()).matches(
                "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
        assertThat(first.path("elapsed_ms").isIntegralNumber()).isTrue();

        JsonNode second = controller.runSimulation(
                objectMapper.createObjectNode().put("case_id", "ieee9_wscc"));
        assertThat(second.path("run_id").asText())
                .isNotEqualTo(first.path("run_id").asText());
    }

}
