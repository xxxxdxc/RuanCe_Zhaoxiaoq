// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.thingsboard.ai.common.channel.TbAiChannelClient;
import com.sconnect.server.queue.util.ScCoreComponent;

@Configuration(proxyBeanMethods = false)
@ScCoreComponent
class ScAiConfiguration {

    @Bean
    TbAiChannelClient scAiChannelClient(@Value("${ai.base_url:https://ai.sconnect.cloud}") String baseUrl) {
        return new TbAiChannelClient(baseUrl);
    }

}
