// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.google.common.hash.Hasher;
import com.google.common.hash.Hashing;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.MoreExecutors;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.mvel2.CompileException;
import org.mvel2.ExecutionContext;
import org.mvel2.MVEL;
import org.mvel2.ParserContext;
import org.mvel2.SandboxedParserConfiguration;
import org.mvel2.ScriptMemoryOverflowException;
import org.mvel2.optimizers.OptimizerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.script.api.AbstractScriptInvokeService;
import com.sconnect.script.api.ScriptType;
import com.sconnect.script.api.ScScriptException;
import com.sconnect.server.common.data.ApiUsageRecordKey;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.stats.StatsType;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.common.stats.ScApiUsageStateClient;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Collections;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executor;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@ConditionalOnProperty(prefix = "scExpression", value = "enabled", havingValue = "true", matchIfMissing = true)
@Service
public class DefaultScExpressionInvokeService extends AbstractScriptInvokeService implements ScExpressionInvokeService {

    private final ConcurrentMap<UUID, String> scriptIdToHash = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, ScExpressionScript> scriptMap = new ConcurrentHashMap<>();
    private Cache<String, Serializable> compiledScriptsCache;

    private SandboxedParserConfiguration parserConfig;
    private final Optional<ScApiUsageStateClient> apiUsageStateClient;
    private final Optional<ScApiUsageReportClient> apiUsageReportClient;

    @Getter
    @Value("${scExpression.max_total_args_size:100000}")
    private long maxTotalArgsSize;
    @Getter
    @Value("${scExpression.max_result_size:300000}")
    private long maxResultSize;
    @Getter
    @Value("${scExpression.max_script_body_size:50000}")
    private long maxScriptBodySize;

    @Getter
    @Value("${scExpression.max_errors:3}")
    private int maxErrors;

    @Getter
    @Value("${scExpression.max_black_list_duration_sec:60}")
    private int maxBlackListDurationSec;

    @Getter
    @Value("${scExpression.max_requests_timeout:0}")
    private long maxInvokeRequestsTimeout;

    @Getter
    @Value("${scExpression.stats.enabled:false}")
    private boolean statsEnabled;

    @Value("${scExpression.thread_pool_size:50}")
    private int threadPoolSize;

    @Value("${scExpression.max_memory_limit_mb:8}")
    private long maxMemoryLimitMb;

    @Value("${scExpression.compiled_scripts_cache_size:1000}")
    private int compiledScriptsCacheSize;

    private ListeningExecutorService executor;

    private final Lock lock = new ReentrantLock();

    protected DefaultScExpressionInvokeService(Optional<ScApiUsageStateClient> apiUsageStateClient, Optional<ScApiUsageReportClient> apiUsageReportClient) {
        this.apiUsageStateClient = apiUsageStateClient;
        this.apiUsageReportClient = apiUsageReportClient;
    }

    @Scheduled(fixedDelayString = "${scExpression.stats.print_interval_ms:10000}")
    public void printStats() {
        super.printStats();
    }

    @SneakyThrows
    @PostConstruct
    @Override
    public void init() {
        super.init();
        OptimizerFactory.setDefaultOptimizer(OptimizerFactory.SAFE_REFLECTIVE);
        parserConfig = ParserContext.enableSandboxedMode();
        parserConfig.addImport("JSON", ScJson.class);
        parserConfig.registerDataType("Date", ScDate.class, val -> 8L);
        parserConfig.registerDataType("Random", Random.class, val -> 8L);
        parserConfig.registerDataType("Calendar", Calendar.class, val -> 8L);
        parserConfig.registerDataType("ScExpressionCfSingleValueArg", ScExpressionCfSingleValueArg.class, ScExpressionCfSingleValueArg::memorySize);
        parserConfig.registerDataType("ScExpressionCfTsRollingArg", ScExpressionCfTsRollingArg.class, ScExpressionCfTsRollingArg::memorySize);
        parserConfig.registerDataType("ScExpressionCfTsDoubleVal", ScExpressionCfTsDoubleVal.class, ScExpressionCfTsDoubleVal::memorySize);
        parserConfig.registerDataType("ScExpressionCfTsRollingData", ScExpressionCfTsRollingData.class, ScExpressionCfTsRollingData::memorySize);
        parserConfig.registerDataType("ScTimeWindow", ScTimeWindow.class, ScTimeWindow::memorySize);
        parserConfig.registerDataType("ScExpressionCfTsDoubleVal", ScExpressionCfTsMultiDoubleVal.class, ScExpressionCfTsMultiDoubleVal::memorySize);
        parserConfig.registerDataType("ScExpressionCfCtx", ScExpressionCfCtx.class, ScExpressionCfCtx::memorySize);

        ScUtils.register(parserConfig);
        executor = MoreExecutors.listeningDecorator(SconnectExecutors.newWorkStealingPool(threadPoolSize, "scExpression-executor"));
        try {
            // Special command to warm up SC_EXPRESSION engine
            Serializable script = compileScript("var warmUp = {}; warmUp");
            MVEL.executeTbExpression(script, new ExecutionContext(parserConfig), Collections.emptyMap());
        } catch (Exception e) {
            // do nothing
        }
        compiledScriptsCache = Caffeine.newBuilder()
                .maximumSize(compiledScriptsCacheSize)
                .build();
    }

    @PreDestroy
    @Override
    public void stop() {
        super.stop();
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    @Override
    protected String getStatsName() {
        return "SC_EXPRESSION Scripts Stats";
    }

    @Override
    protected Executor getCallbackExecutor() {
        return MoreExecutors.directExecutor();
    }

    @Override
    protected boolean isScriptPresent(UUID scriptId) {
        return scriptIdToHash.containsKey(scriptId);
    }

    @Override
    protected boolean isExecEnabled(TenantId tenantId) {
        return !apiUsageStateClient.isPresent() || apiUsageStateClient.get().getApiUsageState(tenantId).isScExpressionExecEnabled();
    }

    @Override
    protected void reportExecution(TenantId tenantId, CustomerId customerId) {
        apiUsageReportClient.ifPresent(client -> client.report(tenantId, customerId, ApiUsageRecordKey.SC_EXPRESSION_EXEC_COUNT, 1));
    }

    @Override
    protected ListenableFuture<UUID> doEvalScript(TenantId tenantId, ScriptType scriptType, String scriptBody, UUID scriptId, String[] argNames) {
        return executor.submit(() -> {
            try {
                String scriptHash = hash(scriptBody, argNames);
                compiledScriptsCache.get(scriptHash, k -> compileScript(scriptBody));
                lock.lock();
                try {
                    scriptIdToHash.put(scriptId, scriptHash);
                    scriptMap.computeIfAbsent(scriptHash, k -> new ScExpressionScript(scriptBody, argNames));
                } finally {
                    lock.unlock();
                }
                return scriptId;
            } catch (CompileException e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.COMPILATION, scriptBody, e);
            } catch (Exception e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.OTHER, scriptBody, e);
            }
        });
    }

    @Override
    protected ScExpressionScriptExecutionTask doInvokeFunction(UUID scriptId, Object[] args) {
        ExecutionContext executionContext = new ExecutionContext(this.parserConfig, maxMemoryLimitMb * 1024 * 1024);
        return new ScExpressionScriptExecutionTask(executionContext, executor.submit(() -> {
            String scriptHash = scriptIdToHash.get(scriptId);
            if (scriptHash == null) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.OTHER, null, new RuntimeException("Script not found!"));
            }
            ScExpressionScript script = scriptMap.get(scriptHash);
            Serializable compiledScript = compiledScriptsCache.get(scriptHash, k -> compileScript(script.getScriptBody()));
            try {
                return MVEL.executeTbExpression(compiledScript, executionContext, script.createVars(args));
            } catch (ScriptMemoryOverflowException e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.OTHER, script.getScriptBody(), new RuntimeException("Script memory overflow!"));
            } catch (Exception e) {
                throw new ScScriptException(scriptId, ScScriptException.ErrorCode.RUNTIME, script.getScriptBody(), e);
            }
        }));
    }

    @Override
    protected void doRelease(UUID scriptId) {
        String scriptHash = scriptIdToHash.remove(scriptId);
        if (scriptHash != null) {
            lock.lock();
            try {
                if (!scriptIdToHash.containsValue(scriptHash)) {
                    scriptMap.remove(scriptHash);
                    compiledScriptsCache.invalidate(scriptHash);
                }
            } finally {
                lock.unlock();
            }
        }
    }

    private static Serializable compileScript(String scriptBody) throws CompileException {
        return MVEL.compileExpression(scriptBody, new ParserContext());
    }

    @SuppressWarnings("UnstableApiUsage")
    protected String hash(String scriptBody, String[] argNames) {
        Hasher hasher = Hashing.murmur3_128().newHasher();
        hasher.putUnencodedChars(scriptBody);
        for (String argName : argNames) {
            hasher.putString(argName, StandardCharsets.UTF_8);
        }
        return hasher.hash().toString();
    }

    @Override
    protected long getMaxEvalRequestsTimeout() {
        return maxInvokeRequestsTimeout * 2;
    }

    @Override
    protected StatsType getStatsType() {
        return StatsType.SC_EXPRESSION_INVOKE;
    }

}
