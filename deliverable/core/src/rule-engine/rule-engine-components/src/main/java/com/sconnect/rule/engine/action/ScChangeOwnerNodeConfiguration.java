// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.action;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.EntityType;

@Data
public class ScChangeOwnerNodeConfiguration implements NodeConfiguration<ScChangeOwnerNodeConfiguration> {

    private String ownerNamePattern;
    private EntityType ownerType;

    private boolean createOwnerIfNotExists;
    private boolean createOwnerOnOriginatorLevel;

    @Override
    public ScChangeOwnerNodeConfiguration defaultConfiguration() {
        ScChangeOwnerNodeConfiguration configuration = new ScChangeOwnerNodeConfiguration();
        configuration.setOwnerType(EntityType.TENANT);
        configuration.setCreateOwnerIfNotExists(false);
        configuration.setCreateOwnerOnOriginatorLevel(false);
        return configuration;
    }
}
