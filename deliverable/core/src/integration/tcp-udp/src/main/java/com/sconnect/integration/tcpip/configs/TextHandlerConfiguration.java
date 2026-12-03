// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.tcpip.configs;

import lombok.Data;
import com.sconnect.integration.api.data.ContentType;
import com.sconnect.integration.tcpip.AbstractIpIntegration;
import com.sconnect.integration.tcpip.HandlerConfiguration;

@Data
public class TextHandlerConfiguration implements HandlerConfiguration {

    private int maxFrameLength;
    private boolean stripDelimiter;
    private TextMessageSeparatorType messageSeparator;
    private String customSeparatorRawValue;
    private String charsetName;

    @Override
    public String getHandlerType() {
        return AbstractIpIntegration.TEXT_PAYLOAD;
    }

    @Override
    public ContentType getUplinkContentType() {
        return ContentType.TEXT;
    }

}
