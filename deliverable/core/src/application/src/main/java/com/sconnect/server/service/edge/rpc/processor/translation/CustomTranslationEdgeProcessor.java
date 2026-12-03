// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.translation;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.translation.CustomTranslation;
import com.sconnect.server.gen.edge.v1.CustomTranslationUpdateMsg;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class CustomTranslationEdgeProcessor extends BaseEdgeProcessor {

    @Override
    public DownlinkMsg convertEdgeEventToDownlink(EdgeEvent edgeEvent, EdgeVersion edgeVersion) {
        DownlinkMsg result = null;
        try {
            CustomTranslation customTranslation = JacksonUtil.treeToValue(edgeEvent.getBody(), CustomTranslation.class);
            if (customTranslation == null) {
                return null;
            }
            UpdateMsgType msgType = getUpdateMsgType(edgeEvent.getAction());
            CustomTranslationUpdateMsg customTranslationMsg = EdgeMsgConstructorUtils.constructCustomTranslationMsg(msgType, customTranslation);
            result = DownlinkMsg.newBuilder()
                    .setDownlinkMsgId(EdgeUtils.nextPositiveInt())
                    .setCustomTranslationUpdateMsg(customTranslationMsg)
                    .build();
        } catch (Exception e) {
            log.error("Can't process custom translation msg [{}]", edgeEvent, e);
        }
        return result;
    }

    @Override
    public ListenableFuture<Void> processEntityNotification(TenantId tenantId, TransportProtos.EdgeNotificationMsgProto edgeNotificationMsg) {
        EdgeEventType type = EdgeEventType.valueOf(edgeNotificationMsg.getType());
        EntityId entityId = EntityIdFactory.getByEdgeEventTypeAndUuid(EdgeEventType.valueOf(edgeNotificationMsg.getEntityType()),
                new UUID(edgeNotificationMsg.getEntityIdMSB(), edgeNotificationMsg.getEntityIdLSB()));
        EdgeId sourceEdgeId = safeGetEdgeId(edgeNotificationMsg.getOriginatorEdgeIdMSB(), edgeNotificationMsg.getOriginatorEdgeIdLSB());
        EdgeEventActionType actionType = EdgeEventActionType.valueOf(edgeNotificationMsg.getAction());
        switch (entityId.getEntityType()) {
            case TENANT -> {
                List<ListenableFuture<Void>> futures = new ArrayList<>();
                if (TenantId.SYS_TENANT_ID.equals(tenantId)) {
                    PageLink pageLink = new PageLink(1000);
                    PageData<TenantId> tenantsIds;
                    do {
                        tenantsIds = edgeCtx.getTenantService().findTenantsIds(pageLink);
                        for (TenantId tenantId1 : tenantsIds.getData()) {
                            futures.addAll(processActionForAllEdgesByTenantId(tenantId1, type, actionType, entityId,
                                    JacksonUtil.toJsonNode(edgeNotificationMsg.getBody()), sourceEdgeId, null));
                        }
                        pageLink = pageLink.nextPageLink();
                    } while (tenantsIds.hasNext());
                } else {
                    futures = processActionForAllEdgesByTenantId(tenantId, type, actionType, entityId,
                            JacksonUtil.toJsonNode(edgeNotificationMsg.getBody()), sourceEdgeId, null);
                }
                return Futures.transform(Futures.allAsList(futures), voids -> null, dbCallbackExecutorService);
            }
            case CUSTOMER -> {
                List<EdgeId> edgesByCustomerId = edgeCtx.getCustomersHierarchyEdgeService().findAllEdgesInHierarchyByCustomerId(tenantId, new CustomerId(entityId.getId()));
                if (edgesByCustomerId != null) {
                    for (EdgeId edgeId : edgesByCustomerId) {
                        saveEdgeEvent(tenantId, edgeId, type, actionType, entityId, JacksonUtil.toJsonNode(edgeNotificationMsg.getBody()));
                    }
                }
            }
        }
        return Futures.immediateFuture(null);
    }

    @Override
    public EdgeEventType getEdgeEventType() {
        return EdgeEventType.CUSTOM_TRANSLATION;
    }

}
