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
public class ScQueueCoreSettings {

    @Value("${queue.core.topic}")
    private String topic;

    @Value("${queue.core.ota.topic:sc_ota_package}")
    private String otaPackageTopic;

    @Value("${queue.core.usage-stats-topic:sc_usage_stats}")
    private String usageStatsTopic;

    @Value("${queue.core.housekeeper.topic:sc_housekeeper}")
    private String housekeeperTopic;

    @Value("${queue.core.housekeeper.reprocessing-topic:sc_housekeeper.reprocessing}")
    private String housekeeperReprocessingTopic;

    @Value("${queue.core.partitions}")
    private int partitions;
}
