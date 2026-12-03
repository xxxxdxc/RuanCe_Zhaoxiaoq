// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.transport;

/**
 * SConnect AI refused the channel handshake with 401 or 403; the reason phrase is shown to the user.
 */
public class ScAiChannelRejectedException extends RuntimeException {

    public ScAiChannelRejectedException(String reason) {
        super(reason);
    }

}
