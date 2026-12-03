// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao;

import com.sconnect.server.common.data.ExportableEntity;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;

import java.util.UUID;

public interface ExportableCustomerEntityDao<T extends ExportableEntity<I>, I extends EntityId> extends ExportableEntityDao<I, T> {

    PageData<I> findIdsByTenantIdAndCustomerId(UUID tenantId, UUID customerId, PageLink pageLink);

}
