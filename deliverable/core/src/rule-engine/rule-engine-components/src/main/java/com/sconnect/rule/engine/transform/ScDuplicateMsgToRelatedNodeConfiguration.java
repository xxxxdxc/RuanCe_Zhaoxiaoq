// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.transform;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScDuplicateMsgToRelatedNodeConfiguration extends ScAbstractTransformNodeConfigurationWithRelationQuery implements NodeConfiguration<ScDuplicateMsgToRelatedNodeConfiguration> {

    @Override
    public ScDuplicateMsgToRelatedNodeConfiguration defaultConfiguration() {
        var configuration = new ScDuplicateMsgToRelatedNodeConfiguration();
        configuration.setRelationsQuery(getDefaultRelationQuery());
        return configuration;
    }

}
