// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.EntityType;

import java.util.Arrays;
import java.util.List;

@Data
public class ScOriginatorTypeFilterNodeConfiguration implements NodeConfiguration<ScOriginatorTypeFilterNodeConfiguration> {

    private List<EntityType> originatorTypes;

    @Override
    public ScOriginatorTypeFilterNodeConfiguration defaultConfiguration() {
        ScOriginatorTypeFilterNodeConfiguration configuration = new ScOriginatorTypeFilterNodeConfiguration();
        configuration.setOriginatorTypes(Arrays.asList(
                EntityType.DEVICE
        ));
        return configuration;
    }
}
