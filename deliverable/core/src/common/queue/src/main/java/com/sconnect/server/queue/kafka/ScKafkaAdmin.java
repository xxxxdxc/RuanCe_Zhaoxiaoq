// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.kafka;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.queue.ScEdgeQueueAdmin;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.util.PropertyUtils;

import java.util.Map;

/**
 * Created by ashvayka on 24.09.18.
 */
@Slf4j
public class ScKafkaAdmin implements ScQueueAdmin, ScEdgeQueueAdmin {

    private final ScKafkaSettings settings;
    private final Map<String, String> topicConfigs;
    @Getter
    private final int numPartitions;

    public ScKafkaAdmin(ScKafkaSettings settings, Map<String, String> topicConfigs) {
        this.settings = settings;
        this.topicConfigs = topicConfigs;
        String numPartitionsStr = topicConfigs.get(ScKafkaTopicConfigs.NUM_PARTITIONS_SETTING);
        if (numPartitionsStr != null) {
            numPartitions = Integer.parseInt(numPartitionsStr);
        } else {
            numPartitions = 1;
        }
    }

    @Override
    public void createTopicIfNotExists(String topic, String properties, boolean force) {
        settings.getAdmin().createTopicIfNotExists(topic, PropertyUtils.getProps(topicConfigs, properties), force);
    }

    @Override
    public void deleteTopic(String topic) {
        settings.getAdmin().deleteTopic(topic);
    }

    @Override
    public void destroy() {
    }

    /**
     * Sync edge notifications offsets from a fat group to a single group per edge
     * */
    public void syncEdgeNotificationsOffsets(String fatGroupId, String newGroupId) {
        try {
            log.info("syncEdgeNotificationsOffsets [{}][{}]", fatGroupId, newGroupId);
            settings.getAdmin().syncOffsetsUnsafe(fatGroupId, newGroupId, newGroupId);
        } catch (Exception e) {
            log.warn("Failed to syncEdgeNotificationsOffsets from {} to {}", fatGroupId, newGroupId, e);
        }
    }

}
