// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.action;

import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.ota.DeviceGroupOtaPackage;
import com.sconnect.server.common.data.ota.OtaPackageType;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.rule.RuleChainType;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

@RuleNode(
        type = ComponentType.ACTION,
        name = "remove from group",
        configClazz = ScRemoveFromGroupConfiguration.class,
        nodeDescription = "Removes Message Originator Entity from Entity Group",
        nodeDetails = "Finds target Entity Group by group name pattern and then removes Originator Entity from this group.",
        configDirective = "scActionNodeRemoveFromGroupConfig",
        icon = "remove_circle",
        ruleChainTypes = RuleChainType.CORE,
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/remove-from-group/"
)
public class ScRemoveFromGroupNode extends ScAbstractGroupActionNode<ScRemoveFromGroupConfiguration> {

    @Override
    protected boolean createGroupIfNotExists() {
        return false;
    }

    @Override
    protected ScRemoveFromGroupConfiguration loadGroupNodeActionConfig(ScNodeConfiguration configuration) throws ScNodeException {
        return ScNodeUtils.convert(configuration, ScRemoveFromGroupConfiguration.class);
    }

    @Override
    protected void doProcessEntityGroupAction(ScContext ctx, ScMsg msg, EntityGroupId entityGroupId) {
        EntityId originatorId = msg.getOriginator();
        ctx.getPeContext().getEntityGroupService().removeEntityFromEntityGroup(ctx.getTenantId(), entityGroupId, originatorId);
        if (originatorId.getEntityType().equals(EntityType.DEVICE)) {
            DeviceGroupOtaPackage fw =
                    ctx.getPeContext().getDeviceGroupOtaPackageService().findDeviceGroupOtaPackageByGroupIdAndType(entityGroupId, OtaPackageType.FIRMWARE);
            DeviceGroupOtaPackage sw =
                    ctx.getPeContext().getDeviceGroupOtaPackageService().findDeviceGroupOtaPackageByGroupIdAndType(entityGroupId, OtaPackageType.SOFTWARE);
            if (fw != null || sw != null) {
                ctx.getOtaPackageStateService().update(ctx.getTenantId(), List.of((DeviceId) originatorId), fw != null, sw != null);
            }
        }
    }

}
