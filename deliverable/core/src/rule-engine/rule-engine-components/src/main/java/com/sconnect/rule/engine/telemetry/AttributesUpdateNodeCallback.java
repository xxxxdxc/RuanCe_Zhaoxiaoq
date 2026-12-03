// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.telemetry;

import jakarta.annotation.Nullable;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

public class AttributesUpdateNodeCallback extends TelemetryNodeCallback {

    private final String scope;
    private final List<AttributeKvEntry> attributes;

    public AttributesUpdateNodeCallback(ScContext ctx, ScMsg msg, String scope, List<AttributeKvEntry> attributes) {
        super(ctx, msg);
        this.scope = scope;
        this.attributes = attributes;
    }

    @Override
    public void onSuccess(@Nullable Void result) {
        ScContext ctx = this.getCtx();
        ScMsg scMsg = this.getMsg();
        ctx.enqueue(ctx.attributesUpdatedActionMsg(scMsg.getOriginator(), ctx.getSelfId(), scope, attributes),
                () -> ctx.tellSuccess(scMsg),
                throwable -> ctx.tellFailure(scMsg, throwable));
    }
}
