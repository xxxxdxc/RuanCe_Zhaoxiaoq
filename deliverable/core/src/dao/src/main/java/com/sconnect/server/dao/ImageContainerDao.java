// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao;

import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.id.TenantId;

import java.util.List;

public interface ImageContainerDao<T extends HasId<?>> {

    List<T> findByTenantAndImageLink(TenantId tenantId, String imageUrl, int limit);

    List<T> findByImageLink(String imageUrl, int limit);

}
