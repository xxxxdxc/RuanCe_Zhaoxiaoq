// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.external;

import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.msg.ScMsg;

public abstract class ScAbstractExternalNode implements ScNode {

    protected boolean forceAck;

    public void init(ScContext ctx) {
        this.forceAck = ctx.isExternalNodeForceAck();
    }

    protected void tellSuccess(ScContext ctx, ScMsg scMsg) {
        if (forceAck) {
            ctx.enqueueForTellNext(scMsg.copyWithNewCtx().build(), ScNodeConnectionType.SUCCESS);
        } else {
            ctx.tellSuccess(scMsg);
        }
    }

    protected void tellFailure(ScContext ctx, ScMsg scMsg, Throwable t) {
        if (forceAck) {
            if (t == null) {
                ctx.enqueueForTellNext(scMsg.copyWithNewCtx().build(), ScNodeConnectionType.FAILURE);
            } else {
                ctx.enqueueForTellFailure(scMsg.copyWithNewCtx().build(), t);
            }
        } else {
            if (t == null) {
                ctx.tellNext(scMsg, ScNodeConnectionType.FAILURE);
            } else {
                ctx.tellFailure(scMsg, t);
            }
        }
    }

    protected ScMsg ackIfNeeded(ScContext ctx, ScMsg msg) {
        if (forceAck) {
            ctx.ack(msg);
            return msg.copyWithNewCtx().build();
        } else {
            return msg;
        }
    }

}
