// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.transform;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.group.EntityGroup;

@Data
public class ScDuplicateMsgToGroupByNameNodeConfiguration implements NodeConfiguration<ScDuplicateMsgToGroupByNameNodeConfiguration> {

    private boolean searchEntityGroupForTenantOnly;
    private boolean considerMessageOriginatorAsAGroupOwner;
    private EntityType groupType;
    private String groupName;

    @Override
    public ScDuplicateMsgToGroupByNameNodeConfiguration defaultConfiguration() {
        var configuration = new ScDuplicateMsgToGroupByNameNodeConfiguration();
        configuration.setSearchEntityGroupForTenantOnly(false);
        configuration.setConsiderMessageOriginatorAsAGroupOwner(true);
        configuration.setGroupType(EntityType.USER);
        configuration.setGroupName(EntityGroup.GROUP_ALL_NAME);
        return configuration;
    }
}
