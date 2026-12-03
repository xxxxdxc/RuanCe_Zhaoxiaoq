// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.SendEmailUplinkMsg;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;

/**
 * Converts a SEND_EMAIL cloud event into a {@link SendEmailUplinkMsg}. The Edge does not render or
 * transmit the mail itself; it forwards the serialized {@code EdgeMailRequest} (carried in the cloud
 * event body) to the Cloud, which resolves the config, renders and sends via its own SMTP.
 */
@Slf4j
@Component
@ScCoreComponent
public class MailCloudProcessor {

    public UplinkMsg convertSendEmailEventToUplink(CloudEvent cloudEvent) {
        log.trace("Executing convertSendEmailEventToUplink, cloudEvent [{}]", cloudEvent);
        TenantId tenantId = cloudEvent.getTenantId();
        SendEmailUplinkMsg sendEmailUplinkMsg = SendEmailUplinkMsg.newBuilder()
                .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                .setRequest(JacksonUtil.toString(cloudEvent.getEntityBody()))
                .build();

        return UplinkMsg.newBuilder()
                .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                .addSendEmailUplinkMsg(sendEmailUplinkMsg)
                .build();
    }

}
