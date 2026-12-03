// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.ek;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.encryptionkey.EncryptionKey;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.EncryptionKeyUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
@Component
@ScCoreComponent
public class EncryptionKeyEdgeProcessor extends BaseEdgeProcessor {

    @Override
    public DownlinkMsg convertEdgeEventToDownlink(EdgeEvent edgeEvent, EdgeVersion edgeVersion) {
        if (EdgeEventActionType.ADDED.equals(edgeEvent.getAction())) {
            EncryptionKey encryptionKey = edgeCtx.getEncryptionService().findByTenantId(edgeEvent.getTenantId());
            if (encryptionKey != null) {
                UpdateMsgType msgType = getUpdateMsgType(edgeEvent.getAction());
                EncryptionKeyUpdateMsg encryptionKeyUpdateMsg =
                        EdgeMsgConstructorUtils.constructEncryptionKeyUpdatedMsg(msgType, encryptionKey);
                return DownlinkMsg.newBuilder()
                        .setDownlinkMsgId(EdgeUtils.nextPositiveInt())
                        .addEncryptionKeyUpdateMsg(encryptionKeyUpdateMsg)
                        .build();
            } else {
                log.warn("EncryptionKey not found for tenantId: {}", edgeEvent.getTenantId());
            }
        }
        return null;
    }

    @Override
    public EdgeEventType getEdgeEventType() {
        return EdgeEventType.ENCRYPTION_KEY;
    }

}
