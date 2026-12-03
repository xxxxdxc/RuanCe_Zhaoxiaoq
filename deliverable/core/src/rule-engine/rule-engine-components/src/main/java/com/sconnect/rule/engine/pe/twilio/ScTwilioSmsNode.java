// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.pe.twilio;

import com.twilio.exception.ApiException;
import com.twilio.http.TwilioRestClient;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import static com.sconnect.common.util.DonAsynchron.withCallback;

@Slf4j
@RuleNode(
        type = ComponentType.EXTERNAL,
        name = "twilio sms",
        configClazz = ScTwilioSmsNodeConfiguration.class,
        nodeDescription = "Sends SMS message via Twilio.",
        nodeDetails = "Will send message payload as SMS message via Twilio.",
        uiResources = {"static/rulenode/twilio-config.js"},
        configDirective = "scActionNodeTwilioSmsConfig",
        icon = "sms",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/external/twilio-sms/",
        hasSecrets = true
)
public class ScTwilioSmsNode implements ScNode {

    private boolean forceAck;
    private ScTwilioSmsNodeConfiguration config;
    private TwilioRestClient twilioRestClient;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.forceAck = ctx.isExternalNodeForceAck();
        this.config = ScNodeUtils.convert(configuration, ScTwilioSmsNodeConfiguration.class);
        this.twilioRestClient = new TwilioRestClient.Builder(this.config.getAccountSid(), this.config.getAccountToken()).build();
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        log.trace("[{}][{}] Msg received: {}", ctx.getTenantId().getId(), ctx.getSelfId().getId(), msg);
        var scMsg = ackIfNeeded(ctx, msg);
        try {
            withCallback(ctx.getExternalCallExecutor().executeAsync(() -> {
                        sendSms(ctx, scMsg);
                        return null;
                    }),
                    ok -> {
                        log.trace("[{}][{}] Successfully processed msg: {}", ctx.getTenantId().getId(), ctx.getSelfId().getId(), scMsg);
                        if (forceAck) {
                            ctx.enqueueForTellNext(scMsg.copyWithNewCtx().build(), ScNodeConnectionType.SUCCESS);
                        } else {
                            ctx.tellNext(scMsg, ScNodeConnectionType.SUCCESS);
                        }
                    },
                    fail -> {
                        logFailure(ctx, scMsg, fail);
                        if (forceAck) {
                            ctx.enqueueForTellFailure(scMsg.copyWithNewCtx().build(), fail);
                        } else {
                            ctx.tellFailure(scMsg, fail);
                        }
                    });
        } catch (Exception ex) {
            logFailure(ctx, scMsg, ex);
            ctx.tellFailure(scMsg, ex);
        }
    }

    private ScMsg ackIfNeeded(ScContext ctx, ScMsg msg) {
        if (forceAck) {
            ctx.ack(msg);
            return msg.copyWithNewCtx().build();
        } else {
            return msg;
        }
    }

    private void logFailure(ScContext ctx, ScMsg msg, Throwable fail) {
        String errorMsg = String.format("[%s][%s] Failed to process msg: %s", ctx.getTenantId().getId(), ctx.getSelfId().getId(), msg);
        log.error(errorMsg, fail);
    }

    private void sendSms(ScContext ctx, ScMsg msg) {
        String numberFrom = ScNodeUtils.processPattern(this.config.getNumberFrom(), msg);
        String numbersTo = ScNodeUtils.processPattern(this.config.getNumbersTo(), msg);
        String[] numbersToList = numbersTo.split(",");
        if (numbersToList.length == 0) {
            throw new IllegalArgumentException("To numbers list is empty!");
        }
        for (String numberTo : numbersToList) {
            log.trace("[{}][{}][{}] Sending sms for number: {} ...", ctx.getTenantId().getId(), ctx.getSelfId().getId(), msg.getId(), numbersTo);
            try {
                Message.creator(
                        new PhoneNumber(numberTo.trim()),
                        new PhoneNumber(numberFrom.trim()),
                        msg.getData().replaceAll("^\"|\"$", "").replaceAll("\\\\n", "\n")
                ).create(this.twilioRestClient);
                log.trace("[{}][{}][{}] Sms for number: {} sent successfully!", ctx.getTenantId().getId(), ctx.getSelfId().getId(), msg.getId(), numbersTo);
            } catch (ApiException e) {
                String apiMsg = String.format("[%s][%s] Failed to send sms from number %s to number %s",
                        ctx.getTenantId().getId(), ctx.getSelfId().getId(), numberFrom, numberTo);
                log.debug(apiMsg, e);
                ctx.tellFailure(msg, new RuntimeException(apiMsg, e));
            }
        }
    }

}
