// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.telemetry;

import lombok.Data;
import com.sconnect.rule.engine.analytics.incoming.MathFunction;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.relation.EntitySearchDirection;

import java.util.ArrayList;
import java.util.List;

@Data
public class ScAggLatestTelemetryNodeV2Configuration implements NodeConfiguration<ScAggLatestTelemetryNodeV2Configuration> {

    private static final int MIN_DEDUPLICATION_IN_SEC = 10;

    private String outMsgType;

    private EntitySearchDirection direction;
    private String relationType;
    private long deduplicationInSec;
    private List<AggLatestMapping> aggMappings;

    @Override
    public ScAggLatestTelemetryNodeV2Configuration defaultConfiguration() {
        ScAggLatestTelemetryNodeV2Configuration configuration = new ScAggLatestTelemetryNodeV2Configuration();

        List<AggLatestMapping> aggMappings = new ArrayList<>();
        AggLatestMapping aggMapping = new AggLatestMapping();
        aggMapping.setSource("temperature");
        aggMapping.setSourceScope("LATEST_TELEMETRY");
        aggMapping.setAggFunction(MathFunction.AVG);
        aggMapping.setDefaultValue(0);
        aggMapping.setTarget("latestAvgTemperature");
        aggMappings.add(aggMapping);

        configuration.setAggMappings(aggMappings);
        configuration.setOutMsgType(ScMsgType.POST_TELEMETRY_REQUEST.name());
        return configuration;
    }

    public long getDeduplicationInSec() {
        return Math.max(MIN_DEDUPLICATION_IN_SEC, deduplicationInSec);
    }
}
