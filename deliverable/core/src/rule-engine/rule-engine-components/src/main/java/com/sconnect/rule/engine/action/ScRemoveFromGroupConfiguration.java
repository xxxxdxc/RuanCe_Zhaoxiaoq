// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.action;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
public class ScRemoveFromGroupConfiguration extends ScAbstractGroupActionConfigration implements NodeConfiguration<ScRemoveFromGroupConfiguration> {

    @Override
    public ScRemoveFromGroupConfiguration defaultConfiguration() {
        ScRemoveFromGroupConfiguration configuration = new ScRemoveFromGroupConfiguration();
        configuration.setGroupNamePattern("");
        configuration.setGroupCacheExpiration(300);
        return configuration;
    }

}
