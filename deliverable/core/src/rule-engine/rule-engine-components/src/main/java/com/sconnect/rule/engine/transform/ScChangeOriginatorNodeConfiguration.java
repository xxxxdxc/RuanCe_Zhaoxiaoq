// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.transform;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.api.NodeConfiguration;

import static com.sconnect.rule.engine.transform.OriginatorSource.CUSTOMER;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScChangeOriginatorNodeConfiguration extends ScAbstractTransformNodeConfigurationWithRelationQuery implements NodeConfiguration<ScChangeOriginatorNodeConfiguration> {

    private OriginatorSource originatorSource;
    private String entityType;
    private String entityNamePattern;
    private boolean preserveOriginatorIfCustomer;

    @Override
    public ScChangeOriginatorNodeConfiguration defaultConfiguration() {
        var configuration = new ScChangeOriginatorNodeConfiguration();
        configuration.setOriginatorSource(CUSTOMER);
        configuration.setRelationsQuery(getDefaultRelationQuery());
        configuration.setPreserveOriginatorIfCustomer(false);
        return configuration;
    }
}
