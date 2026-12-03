// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.action;

import lombok.Data;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.relation.EntitySearchDirection;

@Data
public abstract class ScAbstractRelationActionNodeConfiguration {

    private EntitySearchDirection direction;
    private String relationType;

    private EntityType entityType;
    private String entityNamePattern;
    private String entityTypePattern;

}
