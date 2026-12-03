// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data;

import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

public interface ExportableNoTenantIdEntity<I extends EntityId> extends ExportableEntity<I> {

    default void setTenantId(TenantId tenantId){};

}
