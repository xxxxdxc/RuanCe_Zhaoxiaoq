// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai.transport;

import org.thingsboard.ai.common.channel.ChannelFrame;

/**
 * One chat turn or operation on a pooled channel. Callbacks run on the channel's I/O thread and must not block.
 */
interface ScAiChannelExchange {

    void onFrame(ScAiPooledConnection connection, ChannelFrame frame);

    void onClose(int code, String reason);

}
