// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.menu;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.EntityInfo;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.menu.CustomMenu;
import com.sconnect.server.dao.menu.CustomMenuService;
import com.sconnect.server.gen.edge.v1.CustomMenuProto;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class CustomMenuEdgeProcessor extends BaseEdgeProcessor {

    @Autowired
    private CustomMenuService customMenuService;

    @Override
    public DownlinkMsg convertEdgeEventToDownlink(EdgeEvent edgeEvent, EdgeVersion edgeVersion) {
        CustomMenu customMenu = JacksonUtil.convertValue(edgeEvent.getBody(), CustomMenu.class);
        if (customMenu == null) {
            return null;
        }
        try {
            UpdateMsgType msgType = getUpdateMsgType(edgeEvent.getAction());
            CustomMenuProto customMenuProto = null;

            switch (edgeEvent.getAction()) {
                case ADDED, UPDATED -> {
                    List<EntityId> entityIds = customMenuService.findCustomMenuAssigneeList(customMenu).stream().map(EntityInfo::getId).toList();
                    customMenuProto = EdgeMsgConstructorUtils.constructCustomMenuMsg(msgType, customMenu, entityIds);
                }
                case DELETED -> {
                    customMenuProto = EdgeMsgConstructorUtils.constructCustomMenuMsg(msgType, customMenu, null);
                }
            }
            return DownlinkMsg.newBuilder().setDownlinkMsgId(EdgeUtils.nextPositiveInt()).setCustomMenuProto(customMenuProto).build();
        } catch (Exception e) {
            log.error("Error processing custom menu for edgeEvent [{}]", edgeEvent, e);
            return null;
        }
    }

    @Override
    public ListenableFuture<Void> processEntityNotification(TenantId tenantId, TransportProtos.EdgeNotificationMsgProto edgeNotificationMsg) {
        EdgeEventType type = EdgeEventType.valueOf(edgeNotificationMsg.getType());
        EntityId entityId = EntityIdFactory.getByEdgeEventTypeAndUuid(EdgeEventType.valueOf(edgeNotificationMsg.getEntityType()),
                new UUID(edgeNotificationMsg.getEntityIdMSB(), edgeNotificationMsg.getEntityIdLSB()));
        EdgeId sourceEdgeId = safeGetEdgeId(edgeNotificationMsg.getOriginatorEdgeIdMSB(), edgeNotificationMsg.getOriginatorEdgeIdLSB());
        EdgeEventActionType actionType = EdgeEventActionType.valueOf(edgeNotificationMsg.getAction());
        return processActionForAllEdges(tenantId, type, actionType, entityId, JacksonUtil.toJsonNode(edgeNotificationMsg.getBody()), sourceEdgeId);
    }

    @Override
    public EdgeEventType getEdgeEventType() {
        return EdgeEventType.CUSTOM_MENU;
    }

}
