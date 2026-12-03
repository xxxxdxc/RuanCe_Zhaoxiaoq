// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.processor.tenant;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.TenantProfileUpdateMsg;
import com.sconnect.server.gen.edge.v1.TenantUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
@Component
@ScCoreComponent
public class TenantEdgeProcessor extends BaseEdgeProcessor {

    @Override
    public DownlinkMsg convertEdgeEventToDownlink(EdgeEvent edgeEvent, EdgeVersion edgeVersion) {
        TenantId tenantId = TenantId.fromUUID(edgeEvent.getEntityId());
        if (EdgeEventActionType.UPDATED.equals(edgeEvent.getAction())) {
            Tenant tenant = edgeCtx.getTenantService().findTenantById(tenantId);
            if (tenant != null) {
                UpdateMsgType msgType = getUpdateMsgType(edgeEvent.getAction());
                TenantUpdateMsg tenantUpdateMsg = EdgeMsgConstructorUtils.constructTenantUpdateMsg(msgType, tenant);
                TenantProfile tenantProfile = edgeCtx.getTenantProfileService().findTenantProfileById(tenantId, tenant.getTenantProfileId());
                TenantProfileUpdateMsg tenantProfileUpdateMsg = EdgeMsgConstructorUtils.constructTenantProfileUpdateMsg(msgType, tenantProfile);
                return DownlinkMsg.newBuilder()
                        .setDownlinkMsgId(EdgeUtils.nextPositiveInt())
                        .addTenantUpdateMsg(tenantUpdateMsg)
                        .addTenantProfileUpdateMsg(tenantProfileUpdateMsg)
                        .build();
            }
        }
        return null;
    }

    @Override
    public EdgeEventType getEdgeEventType() {
        return EdgeEventType.TENANT;
    }

}
