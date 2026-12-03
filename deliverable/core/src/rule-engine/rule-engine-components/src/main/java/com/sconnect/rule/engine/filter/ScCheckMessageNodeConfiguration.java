// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

import java.util.Collections;
import java.util.List;

@Data
public class ScCheckMessageNodeConfiguration implements NodeConfiguration<ScCheckMessageNodeConfiguration>  {

    private List<String> messageNames;
    private List<String> metadataNames;

    private boolean checkAllKeys;


    @Override
    public ScCheckMessageNodeConfiguration defaultConfiguration() {
        ScCheckMessageNodeConfiguration configuration = new ScCheckMessageNodeConfiguration();
        configuration.setMessageNames(Collections.emptyList());
        configuration.setMetadataNames(Collections.emptyList());
        configuration.setCheckAllKeys(true);
        return configuration;
    }
}
