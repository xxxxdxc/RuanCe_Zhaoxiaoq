// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.simulation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sconnect.server.common.data.exception.SconnectException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * S1 r2 PBI-001/AC04：SimulationService 对内核输出的完整性校验（纯逻辑单测，
 * 不启动内核——经真实 stdio 协议的端到端覆盖由冻结的 SimulationServiceContractTest 负责）。
 *
 * <p>坏输出一律抛 SconnectException(GENERAL)（→ HTTP 5xx），不得以 converged=true
 * 成功返回；未收敛（converged=false）是业务结果，按契约原样透传。
 */
class SimulationServiceOutputValidationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SimulationService service = new SimulationService(objectMapper);

    private JsonNode output(String json) throws Exception {
        return objectMapper.readTree(json);
    }

    private static final String VALID = """
            {"case_id":"ieee9_wscc","f_hz":60.0,"converged":true,
             "check_node":{"bus_id":5,"voltage_kv":336.5379,"vm_pu":0.975472,"unit":"kV"},
             "buses":[
              {"id":1,"vm_pu":1.0,"va_degree":0.0,"voltage_kv":345.0},
              {"id":2,"vm_pu":1.0,"va_degree":9.6687,"voltage_kv":345.0},
              {"id":3,"vm_pu":1.0,"va_degree":4.7711,"voltage_kv":345.0},
              {"id":4,"vm_pu":0.987007,"va_degree":-2.4066,"voltage_kv":340.5174},
              {"id":5,"vm_pu":0.975472,"va_degree":-4.0173,"voltage_kv":336.5379},
              {"id":6,"vm_pu":1.003375,"va_degree":1.9256,"voltage_kv":346.1645},
              {"id":7,"vm_pu":0.985645,"va_degree":0.6215,"voltage_kv":340.0475},
              {"id":8,"vm_pu":0.996185,"va_degree":3.7991,"voltage_kv":343.6839},
              {"id":9,"vm_pu":0.957621,"va_degree":-4.3499,"voltage_kv":330.3793}]}
            """;

    @Test
    void validOutputPasses() throws Exception {
        assertThatCode(() -> service.validateKernelOutput("ieee9_wscc", output(VALID)))
                .doesNotThrowAnyException();
    }

    @Test
    void nonConvergedOutputPassesThrough() throws Exception {
        assertThatCode(() -> service.validateKernelOutput("ieee9_wscc", output(
                "{\"case_id\":\"ieee9_wscc\",\"f_hz\":60.0,\"converged\":false,"
                        + "\"error\":\"power flow did not converge\"}")))
                .doesNotThrowAnyException();
    }

    @Test
    void missingBusIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace(
                        "{\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":336.5379},", ""))))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void duplicateBusIdIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace(
                        "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173",
                        "\"id\":4,\"vm_pu\":0.975472,\"va_degree\":-4.0173"))))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void nullVoltageIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace(
                        "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":336.5379",
                        "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":null"))))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void nonPositiveVoltageIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace(
                        "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":336.5379",
                        "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":0"))))
                .isInstanceOf(SconnectException.class);
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace(
                        "\"id\":9,\"vm_pu\":0.957621,\"va_degree\":-4.3499,\"voltage_kv\":330.3793",
                        "\"id\":9,\"vm_pu\":0.957621,\"va_degree\":-4.3499,\"voltage_kv\":-330.3793"))))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void stringVoltageIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace(
                        "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":336.5379",
                        "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":\"336.5379\""))))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void wrongCaseIdOrFrequencyIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace("\"case_id\":\"ieee9_wscc\"", "\"case_id\":\"other_case\""))))
                .isInstanceOf(SconnectException.class);
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace("\"f_hz\":60.0", "\"f_hz\":50.0"))))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void checkNodeMismatchIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace(
                        "\"check_node\":{\"bus_id\":5,\"voltage_kv\":336.5379",
                        "\"check_node\":{\"bus_id\":5,\"voltage_kv\":340.5174"))))
                .isInstanceOf(SconnectException.class);
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace("\"check_node\":{\"bus_id\":5", "\"check_node\":{\"bus_id\":4"))))
                .isInstanceOf(SconnectException.class);
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace("\"vm_pu\":0.975472,\"unit\":\"kV\"", "\"vm_pu\":0.975472,\"unit\":\"V\""))))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void missingConvergedMarkerIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc",
                output(VALID.replace("\"converged\":true,", ""))))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void wrongBusCountIsRejected() throws Exception {
        // 八行（缺 Bus 9）与十行（多 id=10）都不算完整九节点；结构化构造避免字符串手术。
        JsonNode valid = output(VALID);

        JsonNode eight = valid.deepCopy();
        ((com.fasterxml.jackson.databind.node.ArrayNode) eight.get("buses")).remove(8);
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc", eight))
                .isInstanceOf(SconnectException.class);

        JsonNode ten = valid.deepCopy();
        com.fasterxml.jackson.databind.node.ObjectNode extra =
                (com.fasterxml.jackson.databind.node.ObjectNode) ten.get("buses").get(0).deepCopy();
        extra.put("id", 10);
        ((com.fasterxml.jackson.databind.node.ArrayNode) ten.get("buses")).add(extra);
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc", ten))
                .isInstanceOf(SconnectException.class);
    }

    @Test
    void nonObjectResultIsRejected() throws Exception {
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc", output("[]")))
                .isInstanceOf(SconnectException.class);
        assertThatThrownBy(() -> service.validateKernelOutput("ieee9_wscc", null))
                .isInstanceOf(SconnectException.class);
    }

}
