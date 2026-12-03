// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf;

import com.google.common.util.concurrent.FutureCallback;
import com.sconnect.rule.engine.api.AttributesDeleteRequest;
import com.sconnect.rule.engine.api.AttributesSaveRequest;
import com.sconnect.rule.engine.api.RuleEngineCalculatedFieldQueueService;
import com.sconnect.rule.engine.api.TimeseriesDeleteRequest;
import com.sconnect.rule.engine.api.TimeseriesSaveRequest;
import com.sconnect.server.common.data.kv.AttributesSaveResult;
import com.sconnect.server.common.data.kv.TimeseriesSaveResult;

import java.util.List;

public interface CalculatedFieldQueueService extends RuleEngineCalculatedFieldQueueService {

    /**
     * Filter CFs based on the request entity. Push to the queue if any matching CF exist;
     *
     * @param request - telemetry save request;
     * @param callback
     */
    void pushRequestToQueue(TimeseriesSaveRequest request, TimeseriesSaveResult result, FutureCallback<Void> callback);

    void pushRequestToQueue(AttributesSaveRequest request, AttributesSaveResult result, FutureCallback<Void> callback);

    void pushRequestToQueue(AttributesDeleteRequest request, List<String> result, FutureCallback<Void> callback);

    void pushRequestToQueue(TimeseriesDeleteRequest request, List<String> result, FutureCallback<Void> callback);

}
