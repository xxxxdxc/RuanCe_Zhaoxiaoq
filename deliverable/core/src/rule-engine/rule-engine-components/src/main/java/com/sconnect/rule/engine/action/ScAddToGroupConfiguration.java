// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.action;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
public class ScAddToGroupConfiguration extends ScAbstractGroupActionConfigration implements NodeConfiguration<ScAddToGroupConfiguration> {

    private boolean createGroupIfNotExists;
    private boolean removeFromCurrentGroups;

    @Override
    public ScAddToGroupConfiguration defaultConfiguration() {
        ScAddToGroupConfiguration configuration = new ScAddToGroupConfiguration();
        configuration.setGroupNamePattern("");
        configuration.setCreateGroupIfNotExists(false);
        configuration.setRemoveFromCurrentGroups(false);
        configuration.setGroupCacheExpiration(300);
        return configuration;
    }
}