// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.data.RelationsQuery;
import com.sconnect.rule.engine.util.ScMsgSource;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.data.relation.EntitySearchDirection;
import com.sconnect.server.common.data.relation.RelationEntityTypeFilter;

import java.util.Collections;
import java.util.HashMap;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScGetRelatedDataNodeConfiguration extends ScGetEntityDataNodeConfiguration {

    private RelationsQuery relationsQuery;

    @Override
    public ScGetRelatedDataNodeConfiguration defaultConfiguration() {
        var configuration = new ScGetRelatedDataNodeConfiguration();
        var dataMapping = new HashMap<String, String>();
        dataMapping.putIfAbsent("serialNumber", "sn");
        configuration.setDataMapping(dataMapping);
        configuration.setDataToFetch(DataToFetch.ATTRIBUTES);
        configuration.setFetchTo(ScMsgSource.METADATA);

        var relationsQuery = new RelationsQuery();
        var relationEntityTypeFilter = new RelationEntityTypeFilter(EntityRelation.CONTAINS_TYPE, Collections.emptyList());
        relationsQuery.setDirection(EntitySearchDirection.FROM);
        relationsQuery.setMaxLevel(1);
        relationsQuery.setFilters(Collections.singletonList(relationEntityTypeFilter));
        configuration.setRelationsQuery(relationsQuery);

        return configuration;
    }

}
