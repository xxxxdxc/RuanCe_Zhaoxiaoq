// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.SendSmsUplinkMsg;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;

/**
 * Converts a SEND_SMS cloud event into a {@link SendSmsUplinkMsg}. The Edge does not resolve or transmit
 * the SMS itself; it forwards the serialized {@code EdgeSmsRequest} (carried in the cloud event body) to
 * the Cloud, which resolves the config and sends via its own provider.
 */
@Slf4j
@Component
@ScCoreComponent
public class SmsCloudProcessor {

    public UplinkMsg convertSendSmsEventToUplink(CloudEvent cloudEvent) {
        log.trace("Executing convertSendSmsEventToUplink, cloudEvent [{}]", cloudEvent);
        TenantId tenantId = cloudEvent.getTenantId();
        SendSmsUplinkMsg sendSmsUplinkMsg = SendSmsUplinkMsg.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setRequest(JacksonUtil.toString(cloudEvent.getEntityBody()))
                .build();

        return UplinkMsg.newBuilder()
                .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                .addSendSmsUplinkMsg(sendSmsUplinkMsg)
                .build();
    }

}
