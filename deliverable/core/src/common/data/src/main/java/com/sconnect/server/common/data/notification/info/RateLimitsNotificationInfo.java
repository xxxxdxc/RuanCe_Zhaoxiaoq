// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification.info;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.limit.LimitedApi;

import java.util.Map;

import static com.sconnect.server.common.data.util.CollectionsUtil.mapOf;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RateLimitsNotificationInfo implements RuleOriginatedNotificationInfo {

    private TenantId tenantId;
    private String tenantName;
    private LimitedApi api;
    private EntityId limitLevel;
    private String limitLevelEntityName;

    @Override
    public Map<String, String> getTemplateData() {
        return mapOf(
                "api", api.getLabel(),
                "limitLevelEntityType", limitLevel != null ? limitLevel.getEntityType().getNormalName() : null,
                "limitLevelEntityId", limitLevel != null ? limitLevel.getId().toString() : null,
                "limitLevelEntityName", limitLevelEntityName,
                "tenantName", tenantName,
                "tenantId", tenantId.toString()
        );
    }

    @Override
    public TenantId getAffectedTenantId() {
        return tenantId;
    }

}
