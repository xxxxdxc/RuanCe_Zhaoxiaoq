// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.telemetry;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.AttributesDeleteRequest;
import com.sconnect.rule.engine.api.AttributesSaveRequest;
import com.sconnect.rule.engine.api.RuleEngineTelemetryService;
import com.sconnect.rule.engine.api.TimeseriesDeleteRequest;
import com.sconnect.rule.engine.api.TimeseriesSaveRequest;
import com.sconnect.server.common.data.kv.AttributesSaveResult;
import com.sconnect.server.common.data.kv.TimeseriesSaveResult;

/**
 * Created by ashvayka on 27.03.18.
 */
public interface InternalTelemetryService extends RuleEngineTelemetryService {

    ListenableFuture<TimeseriesSaveResult> saveTimeseriesInternal(TimeseriesSaveRequest request);

    ListenableFuture<AttributesSaveResult> saveAttributesInternal(AttributesSaveRequest request);

    void deleteTimeseriesInternal(TimeseriesDeleteRequest request);

    void deleteAttributesInternal(AttributesDeleteRequest request);

}
