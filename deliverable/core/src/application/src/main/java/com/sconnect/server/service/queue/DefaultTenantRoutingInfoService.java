// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.exception.TenantNotFoundException;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.queue.discovery.TenantRoutingInfo;
import com.sconnect.server.queue.discovery.TenantRoutingInfoService;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Slf4j
@Service
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' || '${service.type:null}'=='" + ScServiceTypes.CORE + "' || '${service.type:null}'=='" + ScServiceTypes.RULE_ENGINE + "'")
public class DefaultTenantRoutingInfoService implements TenantRoutingInfoService {

    @Lazy
    @Autowired
    private ScTenantProfileCache tenantProfileCache;

    @Override
    public TenantRoutingInfo getRoutingInfo(TenantId tenantId) {
        TenantProfile tenantProfile = tenantProfileCache.get(tenantId);
        if (tenantProfile != null) {
            return new TenantRoutingInfo(tenantId, tenantProfile.getId(), tenantProfile.isIsolatedScRuleEngine());
        } else {
            throw new TenantNotFoundException(tenantId);
        }
    }
}
