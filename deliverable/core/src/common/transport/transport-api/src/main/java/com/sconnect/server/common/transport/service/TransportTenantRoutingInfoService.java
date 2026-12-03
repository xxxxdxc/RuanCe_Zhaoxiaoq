// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.transport.TransportTenantProfileCache;
import com.sconnect.server.queue.discovery.TenantRoutingInfo;
import com.sconnect.server.queue.discovery.TenantRoutingInfoService;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Slf4j
@Service
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.TRANSPORT + "'")
public class TransportTenantRoutingInfoService implements TenantRoutingInfoService {

    private final TransportTenantProfileCache tenantProfileCache;

    public TransportTenantRoutingInfoService(TransportTenantProfileCache tenantProfileCache) {
        this.tenantProfileCache = tenantProfileCache;
    }

    @Override
    public TenantRoutingInfo getRoutingInfo(TenantId tenantId) {
        TenantProfile profile = tenantProfileCache.get(tenantId);
        return new TenantRoutingInfo(tenantId, profile.getId(), profile.isIsolatedScRuleEngine());
    }

}
