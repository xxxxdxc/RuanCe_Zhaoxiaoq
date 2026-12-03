// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf.ctx.state;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.actors.ScActorRef;
import com.sconnect.server.common.data.cf.CalculatedFieldType;
import com.sconnect.server.common.data.cf.configuration.Output;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.service.cf.CalculatedFieldResult;
import com.sconnect.server.service.cf.TelemetryCalculatedFieldResult;

import java.util.Map;

@Slf4j
@EqualsAndHashCode(callSuper = true)
public class ScriptCalculatedFieldState extends BaseCalculatedFieldState {

    protected CalculatedFieldScriptEngine scExpressionExpression;

    public ScriptCalculatedFieldState(EntityId entityId) {
        super(entityId);
    }

    @Override
    public void setCtx(CalculatedFieldCtx ctx, ScActorRef actorCtx) {
        super.setCtx(ctx, actorCtx);
        this.scExpressionExpression = ctx.getScExpressionExpressions().get(ctx.getExpression());
    }

    @Override
    public ListenableFuture<CalculatedFieldResult> performCalculation(Map<String, ArgumentEntry> updatedArgs, CalculatedFieldCtx ctx) {
        ListenableFuture<Object> resultFuture = ctx.evaluateScExpressionExpression(scExpressionExpression, this);
        Output output = ctx.getOutput();
        return Futures.transform(resultFuture,
                result -> TelemetryCalculatedFieldResult.builder()
                        .outputStrategy(output.getStrategy())
                        .type(output.getType())
                        .scope(output.getScope())
                        .result(JacksonUtil.valueToTree(result))
                        .build(),
                MoreExecutors.directExecutor()
        );
    }

    @Override
    public CalculatedFieldType getType() {
        return CalculatedFieldType.SCRIPT;
    }

}
