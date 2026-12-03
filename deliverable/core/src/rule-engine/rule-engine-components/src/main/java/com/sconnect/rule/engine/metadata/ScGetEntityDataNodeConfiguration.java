// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.util.ScMsgSource;

import java.util.HashMap;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScGetEntityDataNodeConfiguration extends ScGetMappedDataNodeConfiguration implements NodeConfiguration<ScGetEntityDataNodeConfiguration> {

    private DataToFetch dataToFetch;

    @Override
    public ScGetEntityDataNodeConfiguration defaultConfiguration() {
        var configuration = new ScGetEntityDataNodeConfiguration();
        var dataMapping = new HashMap<String, String>();
        dataMapping.putIfAbsent("alarmThreshold", "threshold");
        configuration.setDataMapping(dataMapping);
        configuration.setDataToFetch(DataToFetch.ATTRIBUTES);
        configuration.setFetchTo(ScMsgSource.METADATA);
        return configuration;
    }

}
