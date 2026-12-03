// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.processor.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.NotificationRuleId;
import com.sconnect.server.common.data.notification.rule.NotificationRule;
import com.sconnect.server.dao.notification.NotificationRuleService;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.gen.edge.v1.NotificationRuleUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
@Component
@ScCoreComponent
public class NotificationRuleEdgeProcessor extends BaseEdgeProcessor {

    @Autowired
    private NotificationRuleService notificationRuleService;

    @Override
    public DownlinkMsg convertEdgeEventToDownlink(EdgeEvent edgeEvent, EdgeVersion edgeVersion) {
        NotificationRuleId notificationRuleId = new NotificationRuleId(edgeEvent.getEntityId());
        DownlinkMsg downlinkMsg = null;
        switch (edgeEvent.getAction()) {
            case ADDED, UPDATED -> {
                NotificationRule notificationRule = notificationRuleService.findNotificationRuleById(edgeEvent.getTenantId(), notificationRuleId);
                if (notificationRule != null) {
                    UpdateMsgType msgType = getUpdateMsgType(edgeEvent.getAction());
                    NotificationRuleUpdateMsg notificationRuleUpdateMsg = EdgeMsgConstructorUtils.constructNotificationRuleUpdateMsg(msgType, notificationRule);
                    downlinkMsg = DownlinkMsg.newBuilder()
                            .setDownlinkMsgId(EdgeUtils.nextPositiveInt())
                            .addNotificationRuleUpdateMsg(notificationRuleUpdateMsg)
                            .build();
                }
            }
            case DELETED -> {
                NotificationRuleUpdateMsg notificationRuleUpdateMsg = EdgeMsgConstructorUtils.constructNotificationRuleDeleteMsg(notificationRuleId);
                downlinkMsg = DownlinkMsg.newBuilder()
                        .setDownlinkMsgId(EdgeUtils.nextPositiveInt())
                        .addNotificationRuleUpdateMsg(notificationRuleUpdateMsg)
                        .build();
            }
        }
        return downlinkMsg;
    }

    @Override
    public EdgeEventType getEdgeEventType() {
        return EdgeEventType.NOTIFICATION_RULE;
    }

}
