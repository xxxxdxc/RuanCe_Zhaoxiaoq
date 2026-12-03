// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.group;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.EntityId;

public record EntityGroupEvictEvent(EntityId ownerId, EntityType entityType, String newGroupName, String oldGroupName) {
}
