// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.util.ScMsgSource;

import java.util.Collections;
import java.util.Set;

@Data
public class ScCopyKeysNodeConfiguration implements NodeConfiguration<ScCopyKeysNodeConfiguration> {

    private ScMsgSource copyFrom;
    private Set<String> keys;

    @Override
    public ScCopyKeysNodeConfiguration defaultConfiguration() {
        ScCopyKeysNodeConfiguration configuration = new ScCopyKeysNodeConfiguration();
        configuration.setKeys(Collections.emptySet());
        configuration.setCopyFrom(ScMsgSource.DATA);
        return configuration;
    }

}
