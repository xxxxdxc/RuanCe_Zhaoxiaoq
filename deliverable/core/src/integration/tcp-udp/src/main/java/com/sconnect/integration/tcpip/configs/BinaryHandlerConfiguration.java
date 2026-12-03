// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.tcpip.configs;

import lombok.Data;
import com.sconnect.integration.api.data.ContentType;
import com.sconnect.integration.tcpip.AbstractIpIntegration;
import com.sconnect.integration.tcpip.HandlerConfiguration;

@Data
public class BinaryHandlerConfiguration implements HandlerConfiguration {

    private String byteOrder;
    private int maxFrameLength;
    private int lengthFieldOffset;
    private int lengthFieldLength;
    private int lengthAdjustment;
    private int initialBytesToStrip;
    private boolean failFast;

    @Override
    public String getHandlerType() {
        return AbstractIpIntegration.BINARY_PAYLOAD;
    }

    @Override
    public ContentType getUplinkContentType() {return ContentType.BINARY;}

}
