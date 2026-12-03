// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.telemetry;

import jakarta.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

@Slf4j
public class AttributesDeleteNodeCallback extends TelemetryNodeCallback {

    private String scope;
    private List<String> keys;

    public AttributesDeleteNodeCallback(ScContext ctx, ScMsg msg, String scope, List<String> keys) {
        super(ctx, msg);
        this.scope = scope;
        this.keys = keys;
    }

    @Override
    public void onSuccess(@Nullable Void result) {
        ScContext ctx = this.getCtx();
        ScMsg scMsg = this.getMsg();
        ctx.enqueue(ctx.attributesDeletedActionMsg(scMsg.getOriginator(), ctx.getSelfId(), scope, keys),
                () -> ctx.tellSuccess(scMsg),
                throwable -> ctx.tellFailure(scMsg, throwable));
    }
}
