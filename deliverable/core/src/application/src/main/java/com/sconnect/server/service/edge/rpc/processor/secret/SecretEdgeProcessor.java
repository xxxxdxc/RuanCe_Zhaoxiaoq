// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.secret;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.SecretId;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.SecretUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
@Component
@ScCoreComponent
public class SecretEdgeProcessor extends BaseEdgeProcessor {

    @Override
    public DownlinkMsg convertEdgeEventToDownlink(EdgeEvent edgeEvent, EdgeVersion edgeVersion) {
        SecretId secretId = new SecretId(edgeEvent.getEntityId());

        switch (edgeEvent.getAction()) {
            case ADDED:
            case UPDATED:
                Secret secret = edgeCtx.getSecretService().findSecretById(edgeEvent.getTenantId(), secretId);
                if (secret != null) {
                    UpdateMsgType msgType = getUpdateMsgType(edgeEvent.getAction());
                    SecretUpdateMsg secretUpdateMsg = EdgeMsgConstructorUtils.constructSecretUpdatedMsg(msgType, secret);

                    return DownlinkMsg.newBuilder()
                            .setDownlinkMsgId(EdgeUtils.nextPositiveInt())
                            .addSecretUpdateMsg(secretUpdateMsg)
                            .build();
                }
                break;

            case DELETED:
                SecretUpdateMsg deleteMsg = EdgeMsgConstructorUtils.constructSecretDeleteMsg(secretId);
                return DownlinkMsg.newBuilder()
                        .setDownlinkMsgId(EdgeUtils.nextPositiveInt())
                        .addSecretUpdateMsg(deleteMsg)
                        .build();
        }

        return null;
    }

    @Override
    public EdgeEventType getEdgeEventType() {
        return EdgeEventType.SECRET;
    }

}
