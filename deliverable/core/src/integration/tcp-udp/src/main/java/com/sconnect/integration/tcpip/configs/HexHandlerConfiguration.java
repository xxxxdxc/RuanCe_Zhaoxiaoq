// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.tcpip.configs;

import lombok.Data;
import com.sconnect.integration.api.data.ContentType;
import com.sconnect.integration.tcpip.AbstractIpIntegration;
import com.sconnect.integration.tcpip.HandlerConfiguration;

@Data
public class HexHandlerConfiguration implements HandlerConfiguration {

    private int maxFrameLength;

    @Override
    public String getHandlerType() {
        return AbstractIpIntegration.HEX_PAYLOAD;
    }

    @Override
    public ContentType getUplinkContentType() {return ContentType.JSON;}

}
