// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.coap.client;

import org.eclipse.californium.core.coap.MediaTypeRegistry;

public class ScCoapContentFormatUtil {

    public static int getContentFormat(int requestFormat, int adaptorFormat) {
        if (isStrict(adaptorFormat)) {
            return adaptorFormat;
        } else {
            return requestFormat != MediaTypeRegistry.UNDEFINED ? requestFormat : adaptorFormat;
        }
    }

    public static boolean isStrict(int contentFormat) {
        return contentFormat == MediaTypeRegistry.APPLICATION_OCTET_STREAM;
    }
}
