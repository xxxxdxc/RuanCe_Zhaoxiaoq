// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.alarm;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.analytics.latest.ParentEntitiesGroup;
import com.sconnect.rule.engine.analytics.latest.ScAbstractLatestNodeConfiguration;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.msg.ScMsgType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScAlarmsCountNodeConfiguration extends ScAbstractLatestNodeConfiguration implements NodeConfiguration<ScAlarmsCountNodeConfiguration> {

    private boolean countAlarmsForChildEntities;
    private List<AlarmsCountMapping> alarmsCountMappings;

    @Override
    public ScAlarmsCountNodeConfiguration defaultConfiguration() {
        ScAlarmsCountNodeConfiguration configuration = new ScAlarmsCountNodeConfiguration();

        configuration.setParentEntitiesQuery(new ParentEntitiesGroup());

        configuration.setCountAlarmsForChildEntities(false);

        List<AlarmsCountMapping> alarmsCountMappings = new ArrayList<>();
        AlarmsCountMapping alarmsCountMapping = new AlarmsCountMapping();
        alarmsCountMapping.setTarget("alarmsCount");
        alarmsCountMappings.add(alarmsCountMapping);

        configuration.setAlarmsCountMappings(alarmsCountMappings);

        configuration.setPeriodTimeUnit(TimeUnit.MINUTES);
        configuration.setPeriodValue(5);
        configuration.setOutMsgType(ScMsgType.POST_TELEMETRY_REQUEST.name());

        return configuration;
    }
}
