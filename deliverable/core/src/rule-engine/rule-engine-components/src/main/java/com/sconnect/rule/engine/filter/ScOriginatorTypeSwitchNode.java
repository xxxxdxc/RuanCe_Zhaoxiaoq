// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import com.sconnect.rule.engine.api.EmptyNodeConfiguration;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.plugin.ComponentType;

@RuleNode(
        type = ComponentType.FILTER,
        name = "entity type switch",
        configClazz = EmptyNodeConfiguration.class,
        relationTypes = {}, // should always be empty. We add the relation types for this node in AnnotationComponentDiscoveryService.
        nodeDescription = "Route incoming messages by Message Originator Type",
        nodeDetails = "Routes messages to chain according to the entity type ('Device', 'Asset', etc.).<br><br>" +
                "Output connections: <i>Message originator type</i> or <code>Failure</code>",
        configDirective = "scNodeEmptyConfig",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/filter/entity-type-switch/"
)
public class ScOriginatorTypeSwitchNode extends ScAbstractTypeSwitchNode {

    @Override
    protected String getRelationType(ScContext ctx, EntityId originator) {
        return originator.getEntityType().getNormalName();
    }

}
