// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.tcpip.configs;

import lombok.Data;
import com.sconnect.integration.api.data.ContentType;
import com.sconnect.integration.tcpip.AbstractIpIntegration;
import com.sconnect.integration.tcpip.HandlerConfiguration;

@Data
public class JsonHandlerConfiguration implements HandlerConfiguration {

    @Override
    public String getHandlerType() {
        return AbstractIpIntegration.JSON_PAYLOAD;
    }

    @Override
    public ContentType getUplinkContentType() {return ContentType.JSON;}

}
