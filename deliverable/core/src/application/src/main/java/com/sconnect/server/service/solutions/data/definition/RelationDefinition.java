// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions.data.definition;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.relation.EntitySearchDirection;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RelationDefinition {

    private EntityType entityType;
    private String entityName;
    private EntitySearchDirection direction;
    private String type;

}
