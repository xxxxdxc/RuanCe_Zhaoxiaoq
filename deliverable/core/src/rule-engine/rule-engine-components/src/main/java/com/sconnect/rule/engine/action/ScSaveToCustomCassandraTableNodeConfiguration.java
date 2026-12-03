// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

import java.util.HashMap;
import java.util.Map;

@Data
public class ScSaveToCustomCassandraTableNodeConfiguration implements NodeConfiguration<ScSaveToCustomCassandraTableNodeConfiguration> {

    private String tableName;
    private Map<String, String> fieldsMapping;
    private int defaultTtl;

    @Override
    public ScSaveToCustomCassandraTableNodeConfiguration defaultConfiguration() {
        ScSaveToCustomCassandraTableNodeConfiguration configuration = new ScSaveToCustomCassandraTableNodeConfiguration();
        configuration.setDefaultTtl(0);
        configuration.setTableName("");
        Map<String, String> map = new HashMap<>();
        map.put("", "");
        configuration.setFieldsMapping(map);
        return configuration;
    }

}
