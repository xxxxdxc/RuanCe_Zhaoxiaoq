// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.telemetry;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.analytics.incoming.MathFunction;
import com.sconnect.rule.engine.analytics.latest.ParentEntitiesGroup;
import com.sconnect.rule.engine.analytics.latest.ScAbstractLatestNodeConfiguration;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.msg.ScMsgType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScAggLatestTelemetryNodeConfiguration extends ScAbstractLatestNodeConfiguration implements NodeConfiguration<ScAggLatestTelemetryNodeConfiguration> {

    private List<AggLatestMapping> aggMappings;

    @Override
    public ScAggLatestTelemetryNodeConfiguration defaultConfiguration() {
        ScAggLatestTelemetryNodeConfiguration configuration = new ScAggLatestTelemetryNodeConfiguration();

        configuration.setParentEntitiesQuery(new ParentEntitiesGroup());

        List<AggLatestMapping> aggMappings = new ArrayList<>();
        AggLatestMapping aggMapping = new AggLatestMapping();
        aggMapping.setSource("temperature");
        aggMapping.setSourceScope("LATEST_TELEMETRY");
        aggMapping.setAggFunction(MathFunction.AVG);
        aggMapping.setDefaultValue(0);
        aggMapping.setTarget("latestAvgTemperature");
        aggMappings.add(aggMapping);

        configuration.setAggMappings(aggMappings);

        configuration.setPeriodTimeUnit(TimeUnit.MINUTES);
        configuration.setPeriodValue(5);
        configuration.setOutMsgType(ScMsgType.POST_TELEMETRY_REQUEST.name());
        return configuration;
    }
}
