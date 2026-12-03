// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.util.ScMsgSource;

import java.util.Map;

@Data
public class ScRenameKeysNodeConfiguration implements NodeConfiguration<ScRenameKeysNodeConfiguration> {

    private ScMsgSource renameIn;
    private Map<String, String> renameKeysMapping;

    @Override
    public ScRenameKeysNodeConfiguration defaultConfiguration() {
        ScRenameKeysNodeConfiguration configuration = new ScRenameKeysNodeConfiguration();
        configuration.setRenameKeysMapping(Map.of("temperatureCelsius", "temperature"));
        configuration.setRenameIn(ScMsgSource.DATA);
        return configuration;
    }

}
