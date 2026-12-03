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
public class ScQueueVersionControlSettings {

    @Value("${queue.versioncontrol.topic:sc_version_control}")
    private String topic;

    @Value("${queue.versioncontrol.usage-stats-topic:sc_usage_stats}")
    private String usageStatsTopic;

    @Value("${queue.versioncontrol.partitions:10}")
    private int partitions;
}
