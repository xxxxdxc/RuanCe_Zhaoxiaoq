// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.util.ScMsgSource;

import java.util.Collections;
import java.util.Set;

@Data
public class ScDeleteKeysNodeConfiguration implements NodeConfiguration<ScDeleteKeysNodeConfiguration> {

    private ScMsgSource deleteFrom;
    private Set<String> keys;

    @Override
    public ScDeleteKeysNodeConfiguration defaultConfiguration() {
        ScDeleteKeysNodeConfiguration configuration = new ScDeleteKeysNodeConfiguration();
        configuration.setKeys(Collections.emptySet());
        configuration.setDeleteFrom(ScMsgSource.DATA);
        return configuration;
    }

}
