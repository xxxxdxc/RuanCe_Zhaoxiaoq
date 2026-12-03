// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.incoming;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.analytics.incoming.state.StatePersistPolicy;
import com.sconnect.rule.engine.analytics.latest.ParentEntitiesGroup;
import com.sconnect.rule.engine.analytics.latest.ScAbstractLatestNodeConfiguration;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.msg.ScMsgType;

import java.util.concurrent.TimeUnit;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScSimpleAggMsgNodeConfiguration extends ScAbstractLatestNodeConfiguration implements NodeConfiguration<ScSimpleAggMsgNodeConfiguration> {

    private String mathFunction;

    private AggIntervalType aggIntervalType;
    private String timeZoneId;
    //For Static Intervals
    private String aggIntervalTimeUnit;
    private int aggIntervalValue;

    private boolean autoCreateIntervals;

    private String intervalPersistencePolicy;
    private String intervalCheckTimeUnit;
    private int intervalCheckValue;

    private String inputValueKey;
    private String outputValueKey;

    private String statePersistencePolicy;
    private String statePersistenceTimeUnit;
    private int statePersistenceValue;

    @Override
    public ScSimpleAggMsgNodeConfiguration defaultConfiguration() {
        ScSimpleAggMsgNodeConfiguration configuration = new ScSimpleAggMsgNodeConfiguration();

        configuration.setMathFunction(MathFunction.AVG.name());
        configuration.setAggIntervalType(AggIntervalType.HOUR);
        configuration.setAggIntervalTimeUnit(TimeUnit.HOURS.name());
        configuration.setAggIntervalValue(1);

        configuration.setAutoCreateIntervals(false);

        configuration.setParentEntitiesQuery(new ParentEntitiesGroup());

        configuration.setPeriodTimeUnit(TimeUnit.MINUTES);
        configuration.setPeriodValue(5);

        configuration.setIntervalPersistencePolicy(IntervalPersistPolicy.ON_EACH_CHECK_AFTER_INTERVAL_END.name());
        configuration.setIntervalCheckTimeUnit(TimeUnit.MINUTES.name());
        configuration.setIntervalCheckValue(1);

        configuration.setInputValueKey("temperature");
        configuration.setOutputValueKey("avgHourlyTemperature");

        configuration.setStatePersistencePolicy(StatePersistPolicy.ON_EACH_CHANGE.name());
        configuration.setStatePersistenceTimeUnit(TimeUnit.MINUTES.name());
        configuration.setStatePersistenceValue(1);
        configuration.setOutMsgType(ScMsgType.POST_TELEMETRY_REQUEST.name());

        return configuration;
    }

}
