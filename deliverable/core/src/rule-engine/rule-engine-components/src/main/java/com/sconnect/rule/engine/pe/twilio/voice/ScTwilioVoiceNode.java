// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.pe.twilio.voice;

import com.twilio.http.TwilioRestClient;
import com.twilio.rest.api.v2010.account.Call;
import com.twilio.twiml.VoiceResponse;
import com.twilio.twiml.voice.Pause;
import com.twilio.twiml.voice.Say;
import com.twilio.twiml.voice.SsmlProsody;
import com.twilio.type.PhoneNumber;
import com.twilio.type.Twiml;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import static com.sconnect.common.util.DonAsynchron.withCallback;

@RuleNode(
        type = ComponentType.EXTERNAL,
        name = "twilio voice",
        configClazz = ScTwilioVoiceNodeConfiguration.class,
        nodeDescription = "Sends voice message via Twilio.",
        nodeDetails = "Will send message payload as voice message via Twilio, using Twilio text to speech service.",
        uiResources = {"static/rulenode/twilio-config.js"},
        configDirective = "scActionNodeTwilioVoiceConfig",
        icon = "phone_in_talk",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/external/twilio-voice/",
        hasSecrets = true
)
public class ScTwilioVoiceNode implements ScNode {

    private boolean forceAck;
    private ScTwilioVoiceNodeConfiguration config;
    private TwilioRestClient twilioRestClient;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.forceAck = ctx.isExternalNodeForceAck();
        this.config = ScNodeUtils.convert(configuration, ScTwilioVoiceNodeConfiguration.class);
        this.twilioRestClient = new TwilioRestClient.Builder(this.config.getAccountSid(), this.config.getAccountToken()).build();
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        var scMsg = ackIfNeeded(ctx, msg);
        withCallback(ctx.getExternalCallExecutor().executeAsync(() -> {
                    sendVoiceMessage(scMsg);
                    return null;
                }),
                ok -> {
                    if (forceAck) {
                        ctx.enqueueForTellNext(scMsg.copyWithNewCtx().build(), ScNodeConnectionType.SUCCESS);
                    } else {
                        ctx.tellSuccess(scMsg);
                    }
                },
                fail -> {
                    if (forceAck) {
                        ctx.enqueueForTellFailure(scMsg.copyWithNewCtx().build(), fail);
                    } else {
                        ctx.tellFailure(scMsg, fail);
                    }
                });
    }

    private ScMsg ackIfNeeded(ScContext ctx, ScMsg msg) {
        if (forceAck) {
            ctx.ack(msg);
            return msg.copyWithNewCtx().build();
        } else {
            return msg;
        }
    }

    private void sendVoiceMessage(ScMsg msg) throws Exception {
        String numberFrom = ScNodeUtils.processPattern(this.config.getNumberFrom(), msg);
        String numbersTo = ScNodeUtils.processPattern(this.config.getNumbersTo(), msg);

        String[] numbersToList = numbersTo.split(",");
        if (StringUtils.isBlank(numbersToList[0])) {
            throw new IllegalArgumentException("To numbers list is empty!");
        }

        String payload = msg.getData();
        payload = payload.substring(1, payload.length() - 1);
        Say.Language language = Say.Language.EN_US;
        for (Say.Language lang : Say.Language.values()) {
            if (lang.toString().equals(config.getLanguage())) {
                language = lang;
                break;
            }
        }

        Say.Voice voice = Say.Voice.MAN;
        for (Say.Voice voiceIter : Say.Voice.values()) {
            if (voiceIter.toString().equals(config.getVoice())) {
                voice = voiceIter;
                break;
            }
        }

        SsmlProsody prosody = new SsmlProsody.Builder(payload)
                .pitch(config.getPitch().toString() + "%")
                .rate(config.getRate().toString() + "%")
                .volume(config.getVolume().toString() + "dB")
                .build();

        Pause startPause = new Pause.Builder().length(config.getStartPause()).build();
        Say say = new Say.Builder().language(language).voice(voice).prosody(prosody).build();
        VoiceResponse response = new VoiceResponse.Builder().pause(startPause).say(say).build();

        for (String numberTo : numbersToList) {
            Call.creator(
                    new PhoneNumber(numberTo.trim()),
                    new PhoneNumber(numberFrom.trim()),
                    new Twiml(response.toXml())
            ).create(this.twilioRestClient);
        }
    }

}
