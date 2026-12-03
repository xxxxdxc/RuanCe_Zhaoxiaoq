// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.query;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.query.AlarmCountQuery;
import com.sconnect.server.common.data.query.AlarmData;
import com.sconnect.server.common.data.query.AlarmDataQuery;
import com.sconnect.server.common.data.query.AvailableEntityKeys;
import com.sconnect.server.common.data.query.AvailableEntityKeysV2;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.EntityData;
import com.sconnect.server.common.data.query.EntityDataQuery;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.Set;

public interface EntityQueryService {

    long countEntitiesByQuery(SecurityUser securityUser, EntityCountQuery query);

    PageData<EntityData> findEntityDataByQuery(SecurityUser securityUser, EntityDataQuery query);

    PageData<AlarmData> findAlarmDataByQuery(SecurityUser securityUser, AlarmDataQuery query);

    long countAlarmsByQuery(SecurityUser securityUser, AlarmCountQuery query);

    ListenableFuture<AvailableEntityKeys> getKeysByQuery(SecurityUser securityUser, TenantId tenantId, EntityDataQuery query,
                                                         boolean isTimeseries, boolean isAttributes, AttributeScope scope);

    ListenableFuture<AvailableEntityKeysV2> findAvailableEntityKeysByQuery(SecurityUser securityUser, EntityDataQuery query,
                                                                           boolean includeTimeseries, boolean includeAttributes,
                                                                           Set<AttributeScope> scopes, boolean includeSamples);

}
