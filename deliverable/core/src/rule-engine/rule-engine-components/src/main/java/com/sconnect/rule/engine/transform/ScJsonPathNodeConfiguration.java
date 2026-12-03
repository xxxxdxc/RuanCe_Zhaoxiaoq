// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
public class ScJsonPathNodeConfiguration implements NodeConfiguration<ScJsonPathNodeConfiguration> {

    static final String DEFAULT_JSON_PATH = "$";
    private String jsonPath;

    @Override
    public ScJsonPathNodeConfiguration defaultConfiguration() {
        ScJsonPathNodeConfiguration configuration = new ScJsonPathNodeConfiguration();
        configuration.setJsonPath(DEFAULT_JSON_PATH);
        return configuration;
    }

}
