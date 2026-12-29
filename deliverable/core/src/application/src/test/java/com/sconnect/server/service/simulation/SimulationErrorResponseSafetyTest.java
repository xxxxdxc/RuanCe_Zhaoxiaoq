package com.sconnect.server.service.simulation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.exception.SconnectErrorResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.io.BufferedReader;
import java.io.PipedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * S1R-13 新增（QA 冻结，TC-N2/D-03/D-04）：API 错误面安全形态断言。
 *
 * <p>判据出处（S1R-12 缺陷语义清单 §3/§6；RED 基线 feat/s1-delivery-v2 @d254638）：
 * <ul>
 * <li>D-04：未知算例 404 响应体 message 回显用户输入原文（SimulationService:562
 *     {@code "Unknown simulation case: " + caseId}，经 SconnectErrorResponseHandler:184-189
 *     原样落入响应体）。应然：message 为固定安全文案，与用户输入无关。</li>
 * <li>D-03：内核/服务异常原文（IOException 消息、cause 类名、OS 消息、内部路径）
 *     拼入 SconnectException message 并透传 API 响应体（SimulationService:169/341/375）。
 *     应然：脱敏错误码 + 固定安全文案，内部细节仅入服务端受控日志。</li>
 * <li>错误分类可区分语义不得弱化（契约 §4:134 / SRS AC02）：未知算例保持
 *     ITEM_NOT_FOUND(32/404)、内核域失败保持 GENERAL(2/5xx)、未收敛保持
 *     200/converged=false 结果形态（不是错误）。</li>
 * </ul>
 *
 * <p>断言口径（S1R-12 §3.4）：响应体 message 即 SconnectException.message
 * （F11 为原样直通，无变换层），因此对真实服务各缺陷构造路径抛出的 message
 * 断言等价于对 API 响应体断言；另以 SconnectErrorResponse.of(...) 直通形态复核。
 * 固定安全文案以「输入无关性 + 稳定性 + 无泄漏标记」冻结（不锁定具体措辞，
 * R-01 获批后的契约判据行不得与本判据冲突）。
 *
 * <p>替身内核沿用 SimulationServiceContractTest 的 Python stdin/stdout 协议形态。
 */
class SimulationErrorResponseSafetyTest {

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

    /** 探针标记：专用串，仓库与环境不会自然出现。 */
    private static final String MARKER = "sconnect-n2-probe";

    private SimulationService openService;

    @AfterEach
    void tearDown() {
        if (openService != null) {
            try {
                openService.shutdown();
            } catch (Exception ignored) {
                // best effort
            }
            openService = null;
        }
    }

    /** TC-N2/D-04：未知算例 404 message 必须为固定安全文案，不得回显请求原文。 */
    @Test
    void unknownCaseApiMessageIsFixedSafeCopyNotInputEcho() {
        SimulationService service = new SimulationService(new ObjectMapper());
        // 探针须通过 [a-z0-9_]+ 字符集校验，才能真正走到未知算例 404 路径（F2），
        // 而不是被 loadCase 字符集分支（F3，message 本身安全）提前拦截。
        String probeA = "nosuchcase_n2_probe_a";
        String probeB = "nosuchcase_n2_probe_b";

        SconnectException exA = assertThrows(SconnectException.class, () -> service.run(probeA));
        SconnectException exB = assertThrows(SconnectException.class, () -> service.run(probeB));

        // 错误分类保持（契约 §4 未知算例行）：ITEM_NOT_FOUND(32) → 404，不因文案收敛而改变。
        assertThat(exA.getErrorCode()).isEqualTo(SconnectErrorCode.ITEM_NOT_FOUND);
        assertThat(exB.getErrorCode()).isEqualTo(SconnectErrorCode.ITEM_NOT_FOUND);

        String msgA = exA.getMessage();
        String msgB = exB.getMessage();
        // 应然形态：固定安全文案（非空，且与用户输入无关——两次不同输入得到同一文案）。
        assertThat(msgA).isNotBlank();
        assertThat(msgB).isNotBlank();
        assertThat(msgA)
                .as("404 message 必须与用户输入无关（固定安全文案；RED 基线 @d254638 "
                        + "SimulationService:562 拼接 'Unknown simulation case: <输入>'）")
                .isEqualTo(msgB);
        // 不得回显请求原文（经 F11 直通即响应体 message 不得含输入原文）。
        assertThat(msgA).doesNotContain(probeA);
        assertThat(msgB).doesNotContain(probeB);
        // API 响应体直通形态复核（F11：SconnectErrorResponse.of(message, ...) 原样承载）。
        assertThat(SconnectErrorResponse.of(msgA, SconnectErrorCode.ITEM_NOT_FOUND,
                org.springframework.http.HttpStatus.NOT_FOUND).getMessage()).isEqualTo(msgA);
    }

    /** TC-N2/D-03（F9 内核启动失败面）：message 不得携带 OS 消息与实现细节（探测程序名）。 */
    @Test
    void kernelStartFailureApiMessageCarriesNoOsOrImplementationDetail() throws Exception {
        String missingPython = MARKER + "-missing-python";
        SimulationService service = new SimulationService(new ObjectMapper());
        setField(service, "kernelPidFile",
                tmp.resolve("start-failure.pids").toAbsolutePath().toString());
        setField(service, "pythonExecutable", missingPython);
        setField(service, "scriptPath", "script/simulation/simulate_worker.py");
        setField(service, "readTimeoutSeconds", 10L);
        setField(service, "startupTimeoutSeconds", 10L);

        SconnectException ex1 = assertThrows(SconnectException.class, () -> service.run("ieee9_wscc"));
        SconnectException ex2 = assertThrows(SconnectException.class, () -> service.run("ieee9_wscc"));

        // 错误分类保持（契约 §4 内核失败行）：GENERAL(2) → 5xx。
        assertThat(ex1.getErrorCode()).isEqualTo(SconnectErrorCode.GENERAL);
        assertThat(ex2.getErrorCode()).isEqualTo(SconnectErrorCode.GENERAL);

        String msg1 = ex1.getMessage();
        String msg2 = ex2.getMessage();
        assertThat(msg1).isNotBlank();
        // 固定安全文案：同一失败两次观察同形（不携带逐次变化的底层细节）。
        assertThat(msg1)
                .as("内核启动失败的 message 必须为固定安全文案（RED 基线 @d254638 "
                        + "SimulationService:375 拼接 IOException 原文）")
                .isEqualTo(msg2);
        // 无泄漏标记：程序名（实现/配置细节）、OS 错误形态、异常类名。
        assertThat(msg1)
                .doesNotContain(missingPython)
                .doesNotContain("CreateProcess")
                .doesNotContain("error=2")
                .doesNotContain("系统找不到")
                .doesNotContain("No such file")
                .doesNotContain("Exception")
                .doesNotContain("java.");
        // API 响应体直通形态复核。
        assertThat(SconnectErrorResponse.of(msg1, SconnectErrorCode.GENERAL,
                org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR).getMessage()).isEqualTo(msg1);
    }

    /** TC-N2/D-03（F7 内核写失败面）：message 不得携带 IOException/管道 OS 原文与内部路径。 */
    @Test
    void kernelSendFailureApiMessageCarriesNoIoDetail() throws Exception {
        String python = usablePython();
        Assumptions.assumeTrue(python != null, "a working python is required for the kernel contract test");

        Path script = tmp.resolve("send_fail_kernel_" + System.nanoTime() + ".py");
        // 握手后立即退出：进程终结释放管道读端，父进程随后的 spec 写入/刷出踩到断管 IOException。
        Files.writeString(script, String.join("\n",
                "import sys",
                "print('{\"ready\": true}', flush=True)",
                "sys.exit(0)",
                ""), StandardCharsets.UTF_8);

        SimulationService service = new SimulationService(new ObjectMapper());
        openService = service;
        String pidFile = tmp.resolve(script.getFileName() + ".pids").toAbsolutePath().toString();
        setField(service, "kernelPidFile", pidFile);
        setField(service, "pythonExecutable", python);
        setField(service, "scriptPath", script.toAbsolutePath().toString());
        setField(service, "readTimeoutSeconds", 10L);
        setField(service, "startupTimeoutSeconds", 10L);

        SconnectException ex1 = assertThrows(SconnectException.class, () -> service.run("ieee9_wscc"));
        // 第二次观察会重启替身内核后再次踩同一失败面：固定文案应与首次同形。
        SconnectException ex2 = assertThrows(SconnectException.class, () -> service.run("ieee9_wscc"));

        assertThat(ex1.getErrorCode()).isEqualTo(SconnectErrorCode.GENERAL);
        assertThat(ex2.getErrorCode()).isEqualTo(SconnectErrorCode.GENERAL);

        String msg1 = ex1.getMessage();
        assertThat(msg1).isNotBlank();
        assertThat(msg1)
                .as("内核写失败的 message 必须为固定安全文案（RED 基线 @d254638 "
                        + "SimulationService:169 拼接 IOException 原文）")
                .isEqualTo(ex2.getMessage());
        String lowered = msg1.toLowerCase();
        assertThat(lowered)
                .as("无泄漏标记：IO 异常类名、管道/断管 OS 文案、替身内核路径")
                .doesNotContain("java.io")
                .doesNotContain("exception")
                .doesNotContain("pipe")
                .doesNotContain("管道")
                .doesNotContain("关闭")
                .doesNotContain("broken")
                .doesNotContain(script.toAbsolutePath().toString());
    }

    /** TC-N2/D-03（F8 内核读失败面）：message 不得携带 cause 类名与底层 IO 原文。 */
    @Test
    void kernelReadFailureApiMessageCarriesNoCauseClassDetail() throws Exception {
        String python = usablePython();
        Assumptions.assumeTrue(python != null, "a working python is required for the kernel contract test");

        Path script = tmp.resolve("read_fail_kernel_" + System.nanoTime() + ".py");
        Path responseFile = tmp.resolve(script.getFileName() + ".response.txt");
        Files.writeString(responseFile, compact(VALID_OUTPUT), StandardCharsets.UTF_8);
        // 握手后逐行应答（第一轮真实成功），随后挂起保持进程存活。
        Files.writeString(script, String.join("\n",
                "import pathlib, sys, time",
                "response = pathlib.Path(r'" + responseFile.toAbsolutePath() + "').read_text(encoding='utf-8')",
                "print('{\"ready\": true}', flush=True)",
                "for _ in range(8):",
                "    line = sys.stdin.readline()",
                "    if not line:",
                "        break",
                "    sys.stdout.write(response)",
                "    sys.stdout.write('\\n')",
                "    sys.stdout.flush()",
                "time.sleep(60)",
                ""), StandardCharsets.UTF_8);

        SimulationService service = new SimulationService(new ObjectMapper());
        openService = service;
        setField(service, "kernelPidFile",
                tmp.resolve(script.getFileName() + ".pids").toAbsolutePath().toString());
        setField(service, "pythonExecutable", python);
        setField(service, "scriptPath", script.toAbsolutePath().toString());
        setField(service, "readTimeoutSeconds", 10L);
        setField(service, "startupTimeoutSeconds", 10L);

        // 第一轮：内核正常应答（建立"健康内核"前置，失败面由读通道注入）。
        JsonNode ok = service.run("ieee9_wscc");
        assertThat(ok.path("converged").asBoolean(false)).isTrue();

        // 注入断开的读通道：readLine 抛 IOException("Pipe not connected")，
        // 经 Future 包装为 ExecutionException（F8 拼接 e.getCause() 原文的缺陷路径）。
        setField(service, "kernelOut", new BufferedReader(new PipedReader()));

        SconnectException ex = assertThrows(SconnectException.class, () -> service.run("ieee9_wscc"));
        assertThat(ex.getErrorCode()).isEqualTo(SconnectErrorCode.GENERAL);

        String msg = ex.getMessage();
        assertThat(msg).isNotBlank();
        assertThat(msg)
                .as("内核读失败的 message 不得携带 cause 类名/底层 IO 原文（RED 基线 @d254638 "
                        + "SimulationService:341 拼接 e.getCause() toString）")
                .doesNotContain("java.io.IOException")
                .doesNotContain("Pipe not connected")
                .doesNotContain("Exception")
                .doesNotContain("java.");
    }

    /** 分类守卫（契约 §4:134，基线 GREEN）：未收敛是结果不是错误，收敛边界不得被文案收敛弱化。 */
    @Test
    void kernelNonConvergedAnswerRemainsResultNotError() throws Exception {
        String python = usablePython();
        Assumptions.assumeTrue(python != null, "a working python is required for the kernel contract test");

        Path script = tmp.resolve("nonconv_kernel_" + System.nanoTime() + ".py");
        Path responseFile = tmp.resolve(script.getFileName() + ".response.txt");
        Files.writeString(responseFile,
                "{\"case_id\":\"ieee9_wscc\",\"f_hz\":60.0,\"converged\":false,"
                        + "\"error\":\"power flow did not converge\"}",
                StandardCharsets.UTF_8);
        Files.writeString(script, String.join("\n",
                "import pathlib, sys, time",
                "response = pathlib.Path(r'" + responseFile.toAbsolutePath() + "').read_text(encoding='utf-8')",
                "print('{\"ready\": true}', flush=True)",
                "for _ in range(8):",
                "    line = sys.stdin.readline()",
                "    if not line:",
                "        break",
                "    sys.stdout.write(response)",
                "    sys.stdout.write('\\n')",
                "    sys.stdout.flush()",
                "time.sleep(60)",
                ""), StandardCharsets.UTF_8);

        SimulationService service = new SimulationService(new ObjectMapper());
        openService = service;
        setField(service, "kernelPidFile",
                tmp.resolve(script.getFileName() + ".pids").toAbsolutePath().toString());
        setField(service, "pythonExecutable", python);
        setField(service, "scriptPath", script.toAbsolutePath().toString());
        setField(service, "readTimeoutSeconds", 10L);
        setField(service, "startupTimeoutSeconds", 10L);

        // 未收敛（HTTP 200, converged=false）：结果形态，不是异常——修复不得把它并入错误文案。
        JsonNode result = service.run("ieee9_wscc");
        assertThat(result.path("converged").asBoolean(true))
                .as("未收敛结果必须原样透传为 converged=false（不是 5xx 错误）")
                .isFalse();
    }

    private static void setField(SimulationService service, String name, Object value) throws Exception {
        Field field = SimulationService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }

    private static String compact(String output) {
        try {
            return new ObjectMapper().readTree(output).toString();
        } catch (Exception e) {
            return output;
        }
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
}
