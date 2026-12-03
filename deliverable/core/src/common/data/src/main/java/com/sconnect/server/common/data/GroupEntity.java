// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data;

import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.HasId;

public interface GroupEntity<I extends EntityId> extends HasId<I>, HasName, TenantEntity, HasCustomerId, HasOwnerId {
}
