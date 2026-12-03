// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.settings;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Lazy
@Data
@Component
public class ScQueueTransportNotificationSettings {

    @Value("${queue.transport.notifications_topic:sc_transport.notifications}")
    private String notificationsTopic;

    @Value("${queue.transport.poll_interval:25}")
    private long transportPollInterval;

}
