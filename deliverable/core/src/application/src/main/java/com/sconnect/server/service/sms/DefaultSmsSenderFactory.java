// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sms;

import org.springframework.stereotype.Component;
import com.sconnect.rule.engine.api.sms.SmsSender;
import com.sconnect.rule.engine.api.sms.SmsSenderFactory;
import com.sconnect.server.common.data.sms.config.AwsSnsSmsProviderConfiguration;
import com.sconnect.server.common.data.sms.config.SmppSmsProviderConfiguration;
import com.sconnect.server.common.data.sms.config.SmsProviderConfiguration;
import com.sconnect.server.common.data.sms.config.TwilioSmsProviderConfiguration;
import com.sconnect.server.service.sms.aws.AwsSmsSender;
import com.sconnect.server.service.sms.smpp.SmppSmsSender;
import com.sconnect.server.service.sms.twilio.TwilioSmsSender;

@Component
public class DefaultSmsSenderFactory implements SmsSenderFactory {

    @Override
    public SmsSender createSmsSender(SmsProviderConfiguration config) {
        return switch (config.getType()) {
            case AWS_SNS -> new AwsSmsSender((AwsSnsSmsProviderConfiguration) config);
            case TWILIO -> new TwilioSmsSender((TwilioSmsProviderConfiguration) config);
            case SMPP -> new SmppSmsSender((SmppSmsProviderConfiguration) config);
            default -> throw new RuntimeException("Unknown SMS provider type " + config.getType());
        };
    }

}
