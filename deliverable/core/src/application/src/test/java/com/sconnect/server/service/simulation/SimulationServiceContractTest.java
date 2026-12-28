package com.sconnect.server.service.simulation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * S1-005 新增：服务端必须拒绝内核坏输出，而不是把 converged=true 的坏结果原样交给页面
 * （S1 r2 PBI-001/AC04、SC-04/05/06；SAD §3.2 结果完整性校验）。
 *
 * 用可控的 Python 替身内核通过真实的标准输入/输出协议应答：
 * 先发 ready 握手，再对每个请求返回 fixture 指定的响应文本。
 * 失败判定宽松于具体 HTTP 契约（坏输出 → 抛 SconnectException 或返回
 * converged=false 都算明确失败）；返回 converged=true 一律失败。
 *
 * 基线上服务端尚无结果校验（buses 缺项/重复/非正/非 JSON/check_node 不一致未拦截），
 * 这些用例应失败（RED），由 S1-006 实现修复。
 *
 * 注意：run_id 由控制器层生成注入（S1 r2 Q4），不属于 SimulationService 职责，
 * 故本契约测试不覆盖 run_id；run_id 由真实 API 集成测试与前端数据层测试断言。
 */
class SimulationServiceContractTest {

    @TempDir
    Path tmp;

    private static final String VALID_OUTPUT = """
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
    void validKernelOutputIsReturnedAsCompleteSuccess() throws Exception {
        ServiceHarness harness = harness(VALID_OUTPUT);
        try {
            JsonNode result = harness.service.run("ieee9_wscc");
            assertTrue(result.path("converged").asBoolean(false), "合法输出应保持 converged=true");
            assertEquals(9, result.path("buses").size(), "合法输出应带回九节点");
            assertEquals(336.5379, result.path("check_node").path("voltage_kv").asDouble(), 1e-9);
        } finally {
            harness.close();
        }
    }

    @Test
    void missingBusIsRejected() throws Exception {
        assertRejected("缺 Bus 5", VALID_OUTPUT.replace(
                "{\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":336.5379},", ""));
    }

    @Test
    void duplicateBusIdIsRejected() throws Exception {
        assertRejected("重复 id 4 且缺 5", VALID_OUTPUT.replace(
                "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173",
                "\"id\":4,\"vm_pu\":0.975472,\"va_degree\":-4.0173"));
    }

    @Test
    void nullVoltageIsRejected() throws Exception {
        assertRejected("Bus 5 电压为 null", VALID_OUTPUT.replace(
                "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":336.5379",
                "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":null"));
    }

    @Test
    void nonPositiveVoltageIsRejected() throws Exception {
        assertRejected("Bus 5 电压为 0", VALID_OUTPUT.replace(
                "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":336.5379",
                "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":0"));
        assertRejected("Bus 9 电压为负", VALID_OUTPUT.replace(
                "\"id\":9,\"vm_pu\":0.957621,\"va_degree\":-4.3499,\"voltage_kv\":330.3793",
                "\"id\":9,\"vm_pu\":0.957621,\"va_degree\":-4.3499,\"voltage_kv\":-330.3793"));
    }

    @Test
    void stringVoltageIsRejected() throws Exception {
        assertRejected("Bus 5 电压为字符串", VALID_OUTPUT.replace(
                "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":336.5379",
                "\"id\":5,\"vm_pu\":0.975472,\"va_degree\":-4.0173,\"voltage_kv\":\"336.5379\""));
    }

    @Test
    void wrongCaseIdOrFrequencyIsRejected() throws Exception {
        assertRejected("case_id 错配", VALID_OUTPUT.replace("\"case_id\":\"ieee9_wscc\"", "\"case_id\":\"other_case\""));
        assertRejected("f_hz=50 与固定算例 60 Hz 不符", VALID_OUTPUT.replace("\"f_hz\":60.0", "\"f_hz\":50.0"));
    }

    @Test
    void checkNodeMismatchIsRejected() throws Exception {
        assertRejected("check_node.voltage_kv 与 Bus 5 不一致", VALID_OUTPUT.replace(
                "\"check_node\":{\"bus_id\":5,\"voltage_kv\":336.5379",
                "\"check_node\":{\"bus_id\":5,\"voltage_kv\":340.5174"));
        assertRejected("check_node.bus_id=4", VALID_OUTPUT.replace(
                "\"check_node\":{\"bus_id\":5", "\"check_node\":{\"bus_id\":4"));
        assertRejected("check_node.unit=V", VALID_OUTPUT.replace(
                "\"vm_pu\":0.975472,\"unit\":\"kV\"", "\"vm_pu\":0.975472,\"unit\":\"V\""));
    }

    @Test
    void malformedKernelOutputIsRejected() throws Exception {
        assertRejected("内核输出非法 JSON", "{\"case_id\":\"ieee9_wscc\", broken");
    }

    @Test
    void nonConvergedKernelResultIsNotSuccess() throws Exception {
        JsonNode result = null;
        boolean threw = false;
        ServiceHarness harness = harness("{\"case_id\":\"ieee9_wscc\",\"f_hz\":60.0,\"converged\":false,\"error\":\"power flow did not converge\"}");
        try {
            result = harness.service.run("ieee9_wscc");
        } catch (Exception e) {
            threw = true;
        } finally {
            harness.close();
        }
        assertTrue(threw || (result != null && !result.path("converged").asBoolean(true)),
                "未收敛结果不得被当作成功: " + result);
    }

    private void assertRejected(String label, String kernelOutput) throws Exception {
        ServiceHarness harness = harness(kernelOutput);
        JsonNode result = null;
        boolean threw = false;
        try {
            result = harness.service.run("ieee9_wscc");
        } catch (Exception e) {
            threw = true;
        } finally {
            harness.close();
        }
        if (!threw) {
            assertNotNull(result);
            assertFalse(result.path("converged").asBoolean(false),
                    "服务端不得把坏内核输出作为 converged=true 成功返回（" + label + "）: " + result);
        }
    }

    private ServiceHarness harness(String kernelOutput) throws Exception {
        String python = usablePython();
        Assumptions.assumeTrue(python != null, "a working python is required for the contract test");

        Path script = tmp.resolve("fake_kernel_" + System.nanoTime() + ".py");
        Path responseFile = tmp.resolve(script.getFileName() + ".response.txt");
        Files.writeString(responseFile, oneLine(kernelOutput), StandardCharsets.UTF_8);
        String fakeKernel = String.join("\n",
                "import pathlib, sys",
                "response = pathlib.Path(r'" + responseFile.toAbsolutePath() + "').read_text(encoding='utf-8')",
                "print('{\"ready\": true}', flush=True)",
                "line = sys.stdin.readline()",
                "if not line:",
                "    sys.exit(0)",
                "sys.stdout.write(response)",
                "sys.stdout.write('\\n')",
                "sys.stdout.flush()",
                "sys.stdin.readline()",
                "");
        Files.writeString(script, fakeKernel, StandardCharsets.UTF_8);

        SimulationService service = new SimulationService(new ObjectMapper());
        setField(service, "kernelPidFile", tmp.resolve(script.getFileName() + ".pids").toString());
        setField(service, "pythonExecutable", python);
        setField(service, "scriptPath", script.toAbsolutePath().toString());
        setField(service, "readTimeoutSeconds", 10L);
        setField(service, "startupTimeoutSeconds", 10L);
        return new ServiceHarness(service);
    }

    /** The kernel protocol is one JSON document per line; compact valid fixtures. */
    private static String oneLine(String output) {
        try {
            return new ObjectMapper().readTree(output).toString();
        } catch (Exception e) {
            return output;
        }
    }

    private static void setField(SimulationService service, String name, Object value) throws Exception {
        Field field = SimulationService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }

    private static String usablePython() {
        for (String candidate : new String[]{"python", "python3"}) {
            try {
                Process check = new ProcessBuilder(candidate, "-c", "print('SIM_OK')").start();
                if (!check.waitFor(3, TimeUnit.SECONDS) || check.exitValue() != 0) {
                    check.destroyForcibly();
                    continue;
                }
                String output = new String(check.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                if (output.contains("SIM_OK")) {
                    return candidate;
                }
            } catch (Exception ignored) {
                // try next candidate
            }
        }
        return null;
    }

    private static final class ServiceHarness implements AutoCloseable {
        final SimulationService service;

        ServiceHarness(SimulationService service) {
            this.service = service;
        }

        @Override
        public void close() {
            try {
                service.shutdown();
            } catch (Exception ignored) {
                // best effort cleanup
            }
        }
    }
}
