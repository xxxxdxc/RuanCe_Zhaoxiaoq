// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.solutions.data.definition;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.EntityId;

@Data
@AllArgsConstructor
public class EntitySearchKey {

    private final EntityId ownerId;
    private final EntityType entityType;
    private final String entityName;
    private final boolean group;

}
