// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.telemetry;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.telemetry.settings.AttributesProcessingSettings;
import com.sconnect.server.common.data.DataConstants;

import static com.sconnect.rule.engine.telemetry.settings.AttributesProcessingSettings.OnEveryMessage;

@Data
public class ScMsgAttributesNodeConfiguration implements NodeConfiguration<ScMsgAttributesNodeConfiguration> {

    @NotNull
    private AttributesProcessingSettings processingSettings;

    private String scope;

    private boolean notifyDevice;
    private boolean sendAttributesUpdatedNotification;
    private boolean updateAttributesOnlyOnValueChange;

    @Override
    public ScMsgAttributesNodeConfiguration defaultConfiguration() {
        ScMsgAttributesNodeConfiguration configuration = new ScMsgAttributesNodeConfiguration();
        configuration.setProcessingSettings(new OnEveryMessage());
        configuration.setScope(DataConstants.SERVER_SCOPE);
        configuration.setNotifyDevice(false);
        configuration.setSendAttributesUpdatedNotification(false);
        // Since version 1. For an existing rule nodes for version 0. See the ScNode implementation
        configuration.setUpdateAttributesOnlyOnValueChange(true);
        return configuration;
    }

}
