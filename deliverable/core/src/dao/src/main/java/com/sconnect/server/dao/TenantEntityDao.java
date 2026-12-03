// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;

public interface TenantEntityDao<T> {

    default Long countByTenantId(TenantId tenantId) {
        throw new UnsupportedOperationException();
    }

    default PageData<T> findAllByTenantId(TenantId tenantId, PageLink pageLink) {
        throw new UnsupportedOperationException();
    }

}
