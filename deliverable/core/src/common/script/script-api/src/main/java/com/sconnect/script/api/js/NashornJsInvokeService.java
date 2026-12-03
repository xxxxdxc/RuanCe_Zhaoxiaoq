// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.script.api.js;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.MoreExecutors;
import delight.nashornsandbox.NashornSandbox;
import delight.nashornsandbox.NashornSandboxes;
import delight.nashornsandbox.exceptions.ScriptCPUAbuseException;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.script.api.ScScriptException;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.common.stats.ScApiUsageStateClient;

import javax.script.Invocable;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@ConditionalOnProperty(prefix = "js", value = "evaluator", havingValue = "local", matchIfMissing = true)
@Service
public class NashornJsInvokeService extends AbstractJsInvokeService {

    private NashornSandbox sandbox;
    private ScriptEngine engine;
    private ExecutorService monitorExecutorService;
    private ListeningExecutorService jsExecutor;

    private final ReentrantLock evalLock = new ReentrantLock();

    @Value("${js.local.use_js_sandbox}")
    private boolean useJsSandbox;

    @Value("${js.local.monitor_thread_pool_size}")
    private int monitorThreadPoolSize;

    @Value("${js.local.max_cpu_time:8000}") // 8 seconds
    private long maxCpuTime;

    @Value("${js.local.max_memory:104857600}") // 100 MiB
    private long maxMemory;

    @Getter
    @Value("${js.local.max_errors}")
    private int maxErrors;

    @Getter
    @Value("${js.local.max_black_list_duration_sec:60}")
    private int maxBlackListDurationSec;

    @Getter
    @Value("${js.local.max_requests_timeout:0}")
    private long maxInvokeRequestsTimeout;

    @Getter
    @Value("${js.local.stats.enabled:false}")
    private boolean statsEnabled;

    @Value("${js.local.js_thread_pool_size:50}")
    private int jsExecutorThreadPoolSize;

    public NashornJsInvokeService(Optional<ScApiUsageStateClient> apiUsageStateClient, Optional<ScApiUsageReportClient> apiUsageReportClient) {
        super(apiUsageStateClient, apiUsageReportClient);
    }

    @Override
    protected String getStatsName() {
        return "Nashorn JS Invoke Stats";
    }

    @Override
    protected Executor getCallbackExecutor() {
        return MoreExecutors.directExecutor();
    }

    @Scheduled(fixedDelayString = "${js.local.stats.print_interval_ms:10000}")
    public void printStats() {
        super.printStats();
    }

    @PostConstruct
    @Override
    public void init() {
        super.init();
        jsExecutor = MoreExecutors.listeningDecorator(SconnectExecutors.newWorkStealingPool(jsExecutorThreadPoolSize, "nashorn-scriptexecutor"));
        if (useJsSandbox) {
            sandbox = NashornSandboxes.create();
            monitorExecutorService = SconnectExecutors.newWorkStealingPool(monitorThreadPoolSize, "nashorn-js-monitor");
            sandbox.setExecutor(monitorExecutorService);
            sandbox.setMaxCPUTime(maxCpuTime);
            sandbox.setMaxMemory(maxMemory);
            sandbox.allowNoBraces(false);
            sandbox.allowLoadFunctions(true);
            sandbox.setMaxPreparedStatements(30);
            try {
                sandbox.eval(GLOBAL_FUNCTIONS);
                log.info("[js] local engine globals: {}", sandbox.eval(GLOBALS_PROBE));
            } catch (ScriptException e) {
                throw new IllegalStateException("Failed to register the JS global functions", e);
            }
        } else {
            ScriptEngineManager factory = new ScriptEngineManager();
            engine = factory.getEngineByName("nashorn");
            try {
                engine.eval(GLOBAL_FUNCTIONS);
                log.info("[js] local engine globals: {}", engine.eval(GLOBALS_PROBE));
            } catch (ScriptException e) {
                throw new IllegalStateException("Failed to register the JS global functions", e);
            }
        }
    }

    /**
     * Reports which of the documented globals the engine actually exposes.
     *
     * <p>Converter and script-node templates use {@code atob}, {@code btoa} and
     * {@code decodeToString}; when the Node executor was dropped these silently
     * disappeared and the first integration that decoded a payload failed at
     * runtime. Printing the result at startup turns that into a visible fact.
     */
    private static final String GLOBALS_PROBE =
            "'atob=' + typeof atob + ' btoa=' + typeof btoa + ' decodeToString=' + typeof decodeToString";

    /** Helper the engine uses to hand object results over as JSON, like Node does. */
    private static final String TO_JSON_FUNCTION = "__xyToJson";

    /**
     * Function declarations that a script may call without defining them.
     *
     * The remote JS executor runs on Node, where {@code atob} and {@code btoa} are
     * globals, and the integration converter templates rely on them: an integration
     * hands the binary payload to the script base64-encoded. Nashorn has neither, so
     * they are defined here once, in plain JavaScript, to keep one converter script
     * portable between the local and the remote engine.
     */
    static final String GLOBAL_FUNCTIONS = String.join("\n",
            "var atob = function (input) {",
            "    var chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=';",
            "    var str = String(input).replace(/=+$/, '');",
            "    if (str.length % 4 === 1) {",
            "        throw new Error('atob: invalid base64 input');",
            "    }",
            "    var output = '';",
            "    var bc = 0, bs = 0, buffer, idx = 0;",
            "    while ((buffer = str.charAt(idx++))) {",
            "        buffer = chars.indexOf(buffer);",
            "        if (buffer !== -1) {",
            "            bs = bc % 4 ? bs * 64 + buffer : buffer;",
            "            if (bc++ % 4) {",
            "                output += String.fromCharCode(255 & (bs >> (-2 * bc & 6)));",
            "            }",
            "        }",
            "    }",
            "    return output;",
            "};",
            "var btoa = function (input) {",
            "    var str = String(input);",
            "    var chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';",
            "    var output = '';",
            "    var i = 0;",
            "    while (i < str.length) {",
            "        var c1 = str.charCodeAt(i++);",
            "        var has2 = i < str.length;",
            "        var c2 = has2 ? str.charCodeAt(i++) : 0;",
            "        var has3 = i < str.length;",
            "        var c3 = has3 ? str.charCodeAt(i++) : 0;",
            "        if (c1 > 255 || (has2 && c2 > 255) || (has3 && c3 > 255)) {",
            "            throw new Error('btoa: the string contains characters outside of the Latin1 range');",
            "        }",
            "        output += chars.charAt(c1 >> 2);",
            "        output += chars.charAt(((c1 & 3) << 4) | (c2 >> 4));",
            "        output += has2 ? chars.charAt(((c2 & 15) << 2) | (c3 >> 6)) : '=';",
            "        output += has3 ? chars.charAt(c3 & 63) : '=';",
            "    }",
            "    return output;",
            "};",
            "var decodeToString = function (input) {",
            "    var bytes;",
            "    if (typeof input === 'string') {",
            "        var decoded = atob(input);",
            "        bytes = [];",
            "        for (var i = 0; i < decoded.length; i++) {",
            "            bytes.push(decoded.charCodeAt(i) & 0xff);",
            "        }",
            "    } else if (input && typeof input.length === 'number') {",
            "        bytes = input;",
            "    } else {",
            "        throw new Error('decodeToString: unsupported input');",
            "    }",
            "    var output = '';",
            "    var i = 0;",
            "    while (i < bytes.length) {",
            "        var b = bytes[i++] & 0xff;",
            "        if (b < 0x80) {",
            "            output += String.fromCharCode(b);",
            "        } else if (b >= 0xc0 && b < 0xe0) {",
            "            output += String.fromCharCode(((b & 0x1f) << 6) | (bytes[i++] & 0x3f));",
            "        } else if (b >= 0xe0 && b < 0xf0) {",
            "            output += String.fromCharCode(((b & 0x0f) << 12) | ((bytes[i++] & 0x3f) << 6) | (bytes[i++] & 0x3f));",
            "        } else {",
            "            var cp = ((b & 0x07) << 18) | ((bytes[i++] & 0x3f) << 12) | ((bytes[i++] & 0x3f) << 6) | (bytes[i++] & 0x3f);",
            "            cp -= 0x10000;",
            "            output += String.fromCharCode(0xd800 + (cp >> 10), 0xdc00 + (cp & 0x3ff));",
            "        }",
            "    }",
            "    return output;",
            "};",
            "var __xyToJson = function (value) { return JSON.stringify(value); };");

    @PreDestroy
    @Override
    public void stop() {
        super.stop();
        if (monitorExecutorService != null) {
            monitorExecutorService.shutdownNow();
        }
        if (jsExecutor != null) {
            jsExecutor.shutdownNow();
        }
    }

    @Override
    protected ListenableFuture<UUID> doEval(UUID scriptId, JsScriptInfo scriptInfo, String jsScript) {
        // A top-level function declaration creates a non-configurable property on the Nashorn Global
        // that can never be deleted, so every eval/release cycle would grow the Global's PropertyMap
        // shape history forever. Declaring the function inside an IIFE and assigning it to a global
        // property keeps the property configurable, allowing doRelease() to actually delete it.
        // The prefix stays on the first line to preserve line numbering on the raw engine path;
        // the sandbox beautifier reformats the wrapper and shifts reported error lines anyway.
        String wrappedScript = "this['" + scriptInfo.getFunctionName() + "'] = (function() { " + jsScript
                + "\nreturn " + scriptInfo.getFunctionName() + ";\n})();";
        return jsExecutor.submit(() -> {
            try {
                evalLock.lock();
                try {
                    if (useJsSandbox) {
                        sandbox.eval(wrappedScript);
                    } else {
                        engine.eval(wrappedScript);
                    }
                } finally {
                    evalLock.unlock();
                }
                scriptInfoMap.put(scriptId, scriptInfo);
                return scriptId;
            } catch (ScriptException e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.COMPILATION, jsScript, e);
            } catch (ScriptCPUAbuseException e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.TIMEOUT, jsScript, e);
            } catch (Exception e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.OTHER, jsScript, e);
            }
        });
    }

    @Override
    protected ListenableFuture<Object> doInvokeFunction(UUID scriptId, JsScriptInfo scriptInfo, Object[] args) {
        return jsExecutor.submit(() -> {
            try {
                Object result;
                if (useJsSandbox) {
                    result = sandbox.getSandboxedInvocable().invokeFunction(scriptInfo.getFunctionName(), args);
                } else {
                    result = ((Invocable) engine).invokeFunction(scriptInfo.getFunctionName(), args);
                }
                return stringifyObjectResult(result);
            } catch (ScriptException e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.RUNTIME, null, e);
            } catch (Exception e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.OTHER, null, e);
            }
        });
    }

    /**
     * Serialises an object result the way the remote executor does.
     *
     * <p>A script node returns {msg, metadata, msgType} and a converter returns its
     * payload object. On Node the executor runs JSON.stringify before the value
     * crosses the bridge; here the object used to arrive as a Nashorn mirror, whose
     * Java serialisation is empty, so a script node silently produced an empty
     * message. Strings, numbers and booleans stay untouched.
     */
    private Object stringifyObjectResult(Object result) {
        if (result == null || result instanceof CharSequence || result instanceof Number || result instanceof Boolean) {
            return result;
        }
        try {
            Invocable invocable = useJsSandbox ? sandbox.getSandboxedInvocable() : (Invocable) engine;
            return invocable.invokeFunction(TO_JSON_FUNCTION, result);
        } catch (Exception e) {
            log.trace("Could not serialise the script result to JSON", e);
            return result;
        }
    }

    protected void doRelease(UUID scriptId, JsScriptInfo scriptInfo) throws ScriptException {
        String deleteScript = "delete this['" + scriptInfo.getFunctionName() + "'];";
        evalLock.lock();
        try {
            if (useJsSandbox) {
                sandbox.eval(deleteScript);
            } else {
                engine.eval(deleteScript);
            }
        } finally {
            evalLock.unlock();
        }
    }

    @Override
    protected boolean isLocal() {
        return true;
    }
}
