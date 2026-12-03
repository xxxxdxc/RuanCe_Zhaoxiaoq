// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.alarm;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.msg.ScMsgType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScAlarmsCountNodeV2Configuration implements NodeConfiguration<ScAlarmsCountNodeV2Configuration> {
    private List<AlarmsCountMapping> alarmsCountMappings;
    private boolean countAlarmsForPropagationEntities;
    private List<EntityType> propagationEntityTypes;
    private String outMsgType;

    @Override
    public ScAlarmsCountNodeV2Configuration defaultConfiguration() {
        ScAlarmsCountNodeV2Configuration configuration = new ScAlarmsCountNodeV2Configuration();
        List<AlarmsCountMapping> alarmsCountMappings = new ArrayList<>();
        AlarmsCountMapping alarmsCountMapping = new AlarmsCountMapping();
        alarmsCountMapping.setTarget("alarmsCount");
        alarmsCountMappings.add(alarmsCountMapping);

        configuration.setCountAlarmsForPropagationEntities(true);
        configuration.setPropagationEntityTypes(Collections.emptyList());
        configuration.setAlarmsCountMappings(alarmsCountMappings);
        configuration.setOutMsgType(ScMsgType.POST_TELEMETRY_REQUEST.name());
        return configuration;
    }
}
