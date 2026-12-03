// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg;

import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;
import com.sconnect.server.common.msg.gen.MsgProtos;

import java.io.Serializable;
import java.util.LinkedList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Created by ashvayka on 13.01.18.
 */
public final class ScMsgProcessingCtx implements Serializable {

    private final AtomicInteger ruleNodeExecCounter;
    private volatile LinkedList<ScMsgProcessingStackItem> stack;

    public ScMsgProcessingCtx() {
        this(0);
    }

    public ScMsgProcessingCtx(int ruleNodeExecCounter) {
        this(ruleNodeExecCounter, null);
    }

    protected ScMsgProcessingCtx(int ruleNodeExecCounter, LinkedList<ScMsgProcessingStackItem> stack) {
        this.ruleNodeExecCounter = new AtomicInteger(ruleNodeExecCounter);
        this.stack = stack;
    }

    public int getAndIncrementRuleNodeCounter() {
        return ruleNodeExecCounter.getAndIncrement();
    }

    public ScMsgProcessingCtx copy() {
        if (stack == null || stack.isEmpty()) {
            return new ScMsgProcessingCtx(ruleNodeExecCounter.get());
        } else {
            return new ScMsgProcessingCtx(ruleNodeExecCounter.get(), new LinkedList<>(stack));
        }
    }

    public void push(RuleChainId ruleChainId, RuleNodeId ruleNodeId) {
        if (stack == null) {
            stack = new LinkedList<>();
        }
        stack.add(new ScMsgProcessingStackItem(ruleChainId, ruleNodeId));
    }

    public boolean isAlreadyInStack(RuleChainId ruleChainId, RuleNodeId ruleNodeId) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (ScMsgProcessingStackItem item : stack) {
            if (ruleChainId.equals(item.getRuleChainId()) && ruleNodeId.equals(item.getRuleNodeId())) {
                return true;
            }
        }
        return false;
    }

    public ScMsgProcessingStackItem pop() {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return stack.removeLast();
    }

    public static ScMsgProcessingCtx fromProto(MsgProtos.ScMsgProcessingCtxProto ctx) {
        int ruleNodeExecCounter = ctx.getRuleNodeExecCounter();
        if (ctx.getStackCount() > 0) {
            LinkedList<ScMsgProcessingStackItem> stack = new LinkedList<>();
            for (MsgProtos.ScMsgProcessingStackItemProto item : ctx.getStackList()) {
                stack.add(ScMsgProcessingStackItem.fromProto(item));
            }
            return new ScMsgProcessingCtx(ruleNodeExecCounter, stack);
        } else {
            return new ScMsgProcessingCtx(ruleNodeExecCounter);
        }
    }

    public MsgProtos.ScMsgProcessingCtxProto toProto() {
        var ctxBuilder = MsgProtos.ScMsgProcessingCtxProto.newBuilder();
        ctxBuilder.setRuleNodeExecCounter(ruleNodeExecCounter.get());
        if (stack != null) {
            for (ScMsgProcessingStackItem item : stack) {
                ctxBuilder.addStack(item.toProto());
            }
        }
        return ctxBuilder.build();
    }
}
