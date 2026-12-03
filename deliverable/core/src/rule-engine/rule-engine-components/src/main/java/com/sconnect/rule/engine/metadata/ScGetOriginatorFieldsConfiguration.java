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
public class ScGetOriginatorFieldsConfiguration extends ScGetMappedDataNodeConfiguration implements NodeConfiguration<ScGetOriginatorFieldsConfiguration> {

    private boolean ignoreNullStrings;

    @Override
    public ScGetOriginatorFieldsConfiguration defaultConfiguration() {
        var configuration = new ScGetOriginatorFieldsConfiguration();
        var dataMapping = new HashMap<String, String>();
        dataMapping.put("name", "originatorName");
        dataMapping.put("type", "originatorType");
        configuration.setDataMapping(dataMapping);
        configuration.setIgnoreNullStrings(false);
        configuration.setFetchTo(ScMsgSource.METADATA);
        return configuration;
    }

}
