// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.metadata;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.util.ScMsgSource;

import java.util.HashMap;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScGetCustomerAttributeNodeConfiguration extends ScGetEntityDataNodeConfiguration {

    private boolean preserveOriginatorIfCustomer;

    @Override
    public ScGetCustomerAttributeNodeConfiguration defaultConfiguration() {
        var configuration = new ScGetCustomerAttributeNodeConfiguration();
        var dataMapping = new HashMap<String, String>();
        dataMapping.putIfAbsent("alarmThreshold", "threshold");
        configuration.setDataMapping(dataMapping);
        configuration.setDataToFetch(DataToFetch.ATTRIBUTES);
        configuration.setFetchTo(ScMsgSource.METADATA);
        configuration.setPreserveOriginatorIfCustomer(false);
        return configuration;
    }
}
