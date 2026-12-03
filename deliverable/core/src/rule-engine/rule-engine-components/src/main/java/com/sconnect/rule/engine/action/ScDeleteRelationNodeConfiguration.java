// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.data.relation.EntitySearchDirection;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScDeleteRelationNodeConfiguration extends ScAbstractRelationActionNodeConfiguration implements NodeConfiguration<ScDeleteRelationNodeConfiguration> {

    private boolean deleteForSingleEntity;

    @Override
    public ScDeleteRelationNodeConfiguration defaultConfiguration() {
        ScDeleteRelationNodeConfiguration configuration = new ScDeleteRelationNodeConfiguration();
        configuration.setDeleteForSingleEntity(false);
        configuration.setDirection(EntitySearchDirection.FROM);
        configuration.setRelationType(EntityRelation.CONTAINS_TYPE);
        configuration.setEntityNamePattern("");
        return configuration;
    }
}
