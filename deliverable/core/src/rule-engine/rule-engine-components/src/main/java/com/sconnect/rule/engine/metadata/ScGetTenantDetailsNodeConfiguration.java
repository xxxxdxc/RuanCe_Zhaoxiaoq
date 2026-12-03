// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.util.ScMsgSource;

import java.util.Collections;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScGetTenantDetailsNodeConfiguration extends ScAbstractGetEntityDetailsNodeConfiguration implements NodeConfiguration<ScGetTenantDetailsNodeConfiguration> {

    @Override
    public ScGetTenantDetailsNodeConfiguration defaultConfiguration() {
        var configuration = new ScGetTenantDetailsNodeConfiguration();
        configuration.setDetailsList(Collections.emptyList());
        configuration.setFetchTo(ScMsgSource.DATA);
        return configuration;
    }

}
