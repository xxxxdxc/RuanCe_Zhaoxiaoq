// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.settings;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Lazy
@Data
@Component
public class ScQueueCloudEventSettings {

    @Value("${queue.cloud-event.topic}")
    private String topic;

    @Value("${queue.cloud-event.poll-interval}")
    private Long pollInterval;

}
