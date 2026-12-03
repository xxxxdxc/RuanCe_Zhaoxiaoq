// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.pe.twilio;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

/**
 * Created by igor on 5/25/18.
 */
@Data
public class ScTwilioSmsNodeConfiguration implements NodeConfiguration {

    private String numbersTo;
    private String numberFrom;

    private String accountSid;
    private String accountToken;

    @Override
    public NodeConfiguration defaultConfiguration() {
        ScTwilioSmsNodeConfiguration configuration = new ScTwilioSmsNodeConfiguration();
        return configuration;
    }
}
