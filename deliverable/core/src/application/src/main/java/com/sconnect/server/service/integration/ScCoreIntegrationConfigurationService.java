// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.dao.converter.ConverterService;
import com.sconnect.server.dao.integration.IntegrationService;
import com.sconnect.server.dao.secret.SecretConfigurationService;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.List;

@Slf4j
@Service
@ScCoreComponent
@RequiredArgsConstructor
public class ScCoreIntegrationConfigurationService implements IntegrationConfigurationService {

    private final ConverterService converterService;
    private final IntegrationService integrationService;
    private final ScTenantProfileCache tenantProfileCache;
    private final SecretConfigurationService secretConfigurationService;

    @Override
    public List<Integration> getActiveIntegrationList(IntegrationType type, boolean remote) {
        return integrationService.findAllCoreIntegrations(type, remote, true);
    }

    @Override
    public Integration getIntegration(TenantId tenantId, IntegrationId integrationId) {
        Integration integration = integrationService.findIntegrationById(tenantId, integrationId);
        return replaceSecretUsages(tenantId, integration);
    }

    @Override
    public Integration getIntegration(TenantId tenantId, String routingKey) {
        var integrationOpt = integrationService.findIntegrationByRoutingKey(tenantId, routingKey);
        return replaceSecretUsages(tenantId, integrationOpt.orElse(null));
    }

    private Integration replaceSecretUsages(TenantId tenantId, Integration integration) {
        if (integration == null) {
            return null;
        }
        Integration copy = new Integration(integration);
        secretConfigurationService.replaceSecretUsages(tenantId, copy.getConfiguration());
        return copy;
    }

    @Override
    public Converter getConverter(TenantId tenantId, ConverterId converterId) {
        return converterService.findConverterById(tenantId, converterId);
    }

    @Override
    public TenantProfile getTenantProfile(TenantId tenantId) {
        return tenantProfileCache.get(tenantId);
    }

}
