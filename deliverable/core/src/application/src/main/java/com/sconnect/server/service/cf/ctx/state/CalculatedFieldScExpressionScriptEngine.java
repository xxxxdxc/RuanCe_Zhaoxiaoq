// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf.ctx.state;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.script.api.ScriptType;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.id.TenantId;

import javax.script.ScriptException;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@Slf4j
public class CalculatedFieldScExpressionScriptEngine implements CalculatedFieldScriptEngine {

    private final ScExpressionInvokeService scExpressionInvokeService;

    private final UUID scriptId;
    private final TenantId tenantId;

    public CalculatedFieldScExpressionScriptEngine(TenantId tenantId, ScExpressionInvokeService scExpressionInvokeService, String script, String... argNames) {
        this.tenantId = tenantId;
        this.scExpressionInvokeService = scExpressionInvokeService;
        try {
            this.scriptId = this.scExpressionInvokeService.eval(tenantId, ScriptType.CALCULATED_FIELD_SCRIPT, script, argNames).get();
        } catch (Exception e) {
            Throwable t = e;
            if (e instanceof ExecutionException) {
                t = e.getCause();
            }
            throw new IllegalArgumentException("Can't compile script: " + t.getMessage(), t);
        }
    }

    @Override
    public ListenableFuture<Object> executeScriptAsync(Object[] args) {
        log.trace("Executing script async, args {}", args);
        return Futures.transformAsync(scExpressionInvokeService.invokeScript(tenantId, null, this.scriptId, args),
                o -> {
                    try {
                        return Futures.immediateFuture(o);
                    } catch (Exception e) {
                        if (e.getCause() instanceof ScriptException) {
                            return Futures.immediateFailedFuture(e.getCause());
                        } else if (e.getCause() instanceof RuntimeException) {
                            return Futures.immediateFailedFuture(new ScriptException(e.getCause().getMessage()));
                        } else {
                            return Futures.immediateFailedFuture(new ScriptException(e));
                        }
                    }
                }, MoreExecutors.directExecutor());
    }

    @Override
    public ListenableFuture<JsonNode> executeJsonAsync(Object[] args) {
        return Futures.transform(executeScriptAsync(args), JacksonUtil::valueToTree, MoreExecutors.directExecutor());
    }

    @Override
    public void destroy() {
        scExpressionInvokeService.release(this.scriptId);
    }
}
