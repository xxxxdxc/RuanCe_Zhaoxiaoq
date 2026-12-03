// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.SendNotificationUplinkMsg;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;

/**
 * Converts a SEND_NOTIFICATION cloud event into a {@link SendNotificationUplinkMsg}. The Edge forwards the
 * serialized {@code EdgeNotificationRequest} (carried in the cloud event body) to the Cloud, which resolves
 * the channel credentials and delivers (Slack post / FCM push).
 */
@Slf4j
@Component
@ScCoreComponent
public class SendNotificationCloudProcessor {

    public UplinkMsg convertSendNotificationEventToUplink(CloudEvent cloudEvent) {
        log.trace("Executing convertSendNotificationEventToUplink, cloudEvent [{}]", cloudEvent);
        TenantId tenantId = cloudEvent.getTenantId();
        SendNotificationUplinkMsg sendNotificationUplinkMsg = SendNotificationUplinkMsg.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setRequest(JacksonUtil.toString(cloudEvent.getEntityBody()))
                .build();

        return UplinkMsg.newBuilder()
                .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                .addSendNotificationUplinkMsg(sendNotificationUplinkMsg)
                .build();
    }

}
