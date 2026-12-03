// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.gcp.pubsub;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

import java.util.Collections;
import java.util.Map;

@Data
public class ScPubSubNodeConfiguration implements NodeConfiguration<ScPubSubNodeConfiguration> {

    private String projectId;
    private String topicName;
    private Map<String, String> messageAttributes;
    private String serviceAccountKey;
    private String serviceAccountKeyFileName;

    @Override
    public ScPubSubNodeConfiguration defaultConfiguration() {
        ScPubSubNodeConfiguration configuration = new ScPubSubNodeConfiguration();
        configuration.setProjectId("my-google-cloud-project-id");
        configuration.setTopicName("my-pubsub-topic-name");
        configuration.setMessageAttributes(Collections.emptyMap());
        return configuration;
    }
}
