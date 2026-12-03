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
public class ScQueueRemoteJsInvokeSettings {

    @Value("${queue.prefix:}")
    private String prefix;
    @Value("${queue.js.request_topic}")
    private String requestTopic;

    @Value("${queue.js.response_topic_prefix}")
    private String responseTopic;

    @Value("${queue.js.max_pending_requests}")
    private long maxPendingRequests;

    @Value("${queue.js.response_poll_interval}")
    private int responsePollInterval;

    @Value("${queue.js.max_requests_timeout}")
    private long maxRequestsTimeout;

    public String getRequestTopic(){
        return prefix.isBlank() ? requestTopic : prefix + "." + requestTopic;
    }

    public String getResponseTopic(){
        return prefix.isBlank() ? responseTopic : prefix + "." + responseTopic;
    }
}
