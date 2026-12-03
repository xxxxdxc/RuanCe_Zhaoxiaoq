// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.telemetry;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.telemetry.settings.TimeseriesProcessingSettings;

import static com.sconnect.rule.engine.telemetry.settings.TimeseriesProcessingSettings.OnEveryMessage;

@Data
public class ScMsgTimeseriesNodeConfiguration implements NodeConfiguration<ScMsgTimeseriesNodeConfiguration> {

    private long defaultTTL;
    private boolean useServerTs;
    @NotNull
    private TimeseriesProcessingSettings processingSettings;

    @Override
    public ScMsgTimeseriesNodeConfiguration defaultConfiguration() {
        ScMsgTimeseriesNodeConfiguration configuration = new ScMsgTimeseriesNodeConfiguration();
        configuration.setDefaultTTL(0L);
        configuration.setUseServerTs(false);
        configuration.setProcessingSettings(new OnEveryMessage());
        return configuration;
    }

}
