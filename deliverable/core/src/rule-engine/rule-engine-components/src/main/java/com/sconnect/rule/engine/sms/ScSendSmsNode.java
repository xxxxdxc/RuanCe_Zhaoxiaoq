// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.sms;

import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.sms.SmsSender;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.rule.engine.external.ScAbstractExternalNode;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import static com.sconnect.common.util.DonAsynchron.withCallback;

@RuleNode(
        type = ComponentType.EXTERNAL,
        name = "send sms",
        configClazz = ScSendSmsNodeConfiguration.class,
        nodeDescription = "Sends SMS message via SMS provider.",
        nodeDetails = "Will send SMS message by populating target phone numbers and sms message fields using values derived from message metadata.",
        configDirective = "scExternalNodeSendSmsConfig",
        icon = "sms",
        hasSecrets = true,
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/external/send-sms/"
)
public class ScSendSmsNode extends ScAbstractExternalNode {

    private ScSendSmsNodeConfiguration config;
    private SmsSender smsSender;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        super.init(ctx);
        try {
            this.config = ScNodeUtils.convert(configuration, ScSendSmsNodeConfiguration.class);
            if (!this.config.isUseSystemSmsSettings()) {
                smsSender = createSmsSender(ctx);
            }
        } catch (Exception e) {
            throw new ScNodeException(e);
        }
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        var scMsg = ackIfNeeded(ctx, msg);
        try {
            withCallback(ctx.getSmsExecutor().executeAsync(() -> {
                        sendSms(ctx, scMsg);
                        return null;
                    }),
                    ok -> tellSuccess(ctx, scMsg),
                    fail -> tellFailure(ctx, scMsg, fail));
        } catch (Exception ex) {
            ctx.tellFailure(scMsg, ex);
        }
    }

    private void sendSms(ScContext ctx, ScMsg msg) throws Exception {
        String numbersTo = ScNodeUtils.processPattern(this.config.getNumbersToTemplate(), msg);
        String message = ScNodeUtils.processPattern(this.config.getSmsMessageTemplate(), msg);
        String[] numbersToList = numbersTo.split(",");
        if (this.config.isUseSystemSmsSettings()) {
            ctx.getSmsService().sendSms(ctx.getTenantId(), msg.getCustomerId(), numbersToList, message);
        } else {
            for (String numberTo : numbersToList) {
                this.smsSender.sendSms(numberTo, message);
            }
        }
    }

    @Override
    public void destroy() {
        if (this.smsSender != null) {
            this.smsSender.destroy();
        }
    }

    private SmsSender createSmsSender(ScContext ctx) {
        return ctx.getSmsSenderFactory().createSmsSender(this.config.getSmsProviderConfiguration());
    }

}
