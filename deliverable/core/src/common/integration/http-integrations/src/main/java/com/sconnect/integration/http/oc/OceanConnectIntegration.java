// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.http.oc;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.sconnect.integration.api.controller.JsonHttpIntegrationMsg;
import com.sconnect.integration.api.data.UplinkData;
import com.sconnect.integration.http.AbstractHttpIntegration;

import java.util.List;

@Slf4j
public class OceanConnectIntegration extends AbstractHttpIntegration<JsonHttpIntegrationMsg> {

    @Override
    protected ResponseEntity doProcess(JsonHttpIntegrationMsg msg) throws Exception {

        if (!msg.getMsg().has("deviceId")) {
            return fromStatus(HttpStatus.BAD_REQUEST);
        }

        List<UplinkData> uplinkDataList = convertToUplinkDataList(context, msg.getMsgInBytes(), metadataTemplate);
        if (uplinkDataList != null) {
            for (UplinkData data : uplinkDataList) {
                processUplinkDataBlocking(context, data);
                log.trace("[{}] Processing uplink data", data);
            }
        }
        return fromStatus(HttpStatus.OK);
    }

    @Override
    protected String getTypeUplink(JsonHttpIntegrationMsg msg) {
        return "Uplink";
    }

}
