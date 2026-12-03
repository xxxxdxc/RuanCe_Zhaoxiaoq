// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.cf.configuration;

import lombok.Data;
import com.sconnect.server.common.data.AttributeScope;

@Data
public class AttributesOutput implements Output {

    private String name;
    private AttributeScope scope;
    private Integer decimalsByDefault;

    private AttributesOutputStrategy strategy;

    public AttributesOutput() {
        this.strategy = new AttributesRuleChainOutputStrategy();
    }

    @Override
    public OutputType getType() {
        return OutputType.ATTRIBUTES;
    }
}
