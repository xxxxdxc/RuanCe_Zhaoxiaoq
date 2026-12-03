// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.aws.sns;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

@Data
public class ScSnsNodeConfiguration implements NodeConfiguration<ScSnsNodeConfiguration> {

    private String topicArnPattern;
    private String accessKeyId;
    private String secretAccessKey;
    private String region;

    @Override
    public ScSnsNodeConfiguration defaultConfiguration() {
        ScSnsNodeConfiguration configuration = new ScSnsNodeConfiguration();
        configuration.setTopicArnPattern("arn:aws:sns:us-east-1:123456789012:MyNewTopic");
        configuration.setRegion("us-east-1");
        return configuration;
    }
}
