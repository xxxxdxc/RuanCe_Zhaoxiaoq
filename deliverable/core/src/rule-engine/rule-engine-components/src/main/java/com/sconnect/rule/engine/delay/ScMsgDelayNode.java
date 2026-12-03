// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.delay;

import org.apache.commons.lang3.math.NumberUtils;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RuleNode(
        type = ComponentType.ACTION,
        name = "delay (deprecated)",
        configClazz = ScMsgDelayNodeConfiguration.class,
        nodeDescription = "Delays incoming message (deprecated)",
        nodeDetails = "Delays messages for a configurable period. " +
                "Please note, this node acknowledges the message from the current queue (message will be removed from queue). " +
                "Deprecated because the acknowledged message still stays in memory (to be delayed) and this " +
                "does not guarantee that message will be processed even if the \"retry failures and timeouts\" processing strategy will be chosen.",
        icon = "pause",
        configDirective = "scActionNodeMsgDelayConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/delay/"
)
public class ScMsgDelayNode implements ScNode {

    private ScMsgDelayNodeConfiguration config;
    private Map<UUID, ScMsg> pendingMsgs;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.config = ScNodeUtils.convert(configuration, ScMsgDelayNodeConfiguration.class);
        this.pendingMsgs = new HashMap<>();
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        if (msg.isTypeOf(ScMsgType.DELAY_TIMEOUT_SELF_MSG)) {
            ScMsg pendingMsg = pendingMsgs.remove(UUID.fromString(msg.getData()));
            if (pendingMsg != null) {
                ctx.enqueueForTellNext(pendingMsg.copyWithNewCtx()
                        .id(UUID.randomUUID())
                        .build(), ScNodeConnectionType.SUCCESS);
            }
        } else {
            if (pendingMsgs.size() < config.getMaxPendingMsgs()) {
                pendingMsgs.put(msg.getId(), msg);
                ScMsg tickMsg = ctx.newMsg(null, ScMsgType.DELAY_TIMEOUT_SELF_MSG, ctx.getSelfId(), msg.getCustomerId(), ScMsgMetaData.EMPTY, msg.getId().toString());
                ctx.tellSelf(tickMsg, getDelay(msg));
                ctx.ack(msg);
            } else {
                ctx.tellFailure(msg, new RuntimeException("Max limit of pending messages reached!"));
            }
        }
    }

    private long getDelay(ScMsg msg) {
        int periodInSeconds;
        if (config.isUseMetadataPeriodInSecondsPatterns()) {
            if (isParsable(msg, config.getPeriodInSecondsPattern())) {
                periodInSeconds = Integer.parseInt(ScNodeUtils.processPattern(config.getPeriodInSecondsPattern(), msg));
            } else {
                throw new RuntimeException("Can't parse period in seconds from metadata using pattern: " + config.getPeriodInSecondsPattern());
            }
        } else {
            periodInSeconds = config.getPeriodInSeconds();
        }
        return TimeUnit.SECONDS.toMillis(periodInSeconds);
    }

    private boolean isParsable(ScMsg msg, String pattern) {
        return NumberUtils.isParsable(ScNodeUtils.processPattern(pattern, msg));
    }

    @Override
    public void destroy() {
        pendingMsgs.clear();
    }

}
