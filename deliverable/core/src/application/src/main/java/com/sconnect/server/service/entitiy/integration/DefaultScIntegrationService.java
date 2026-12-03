// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.integration;

import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.integration.api.converter.wrapper.ConverterUnwrapper;
import com.sconnect.integration.api.converter.wrapper.ConverterUnwrapperFactory;
import com.sconnect.server.common.data.ConvertersInfo;
import com.sconnect.server.common.data.IntegrationConvertersInfo;
import com.sconnect.server.common.data.LibraryConvertersInfo;
import com.sconnect.server.common.data.converter.ConverterType;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.IntegrationInfo;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.converter.ConverterService;
import com.sconnect.server.dao.integration.IntegrationService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.converter.ConverterLibraryService;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@ScCoreComponent
@RequiredArgsConstructor
public class DefaultScIntegrationService extends AbstractScEntityService implements ScIntegrationService {

    private final IntegrationService integrationService;
    private final ConverterLibraryService converterLibraryService;
    private final ConverterService converterService;

    @Override
    public PageData<IntegrationInfo> findTenantIntegrationInfos(TenantId tenantId, PageLink pageLink, boolean isEdgeTemplate) {
        if (isEdgeTemplate) {
            PageData<IntegrationInfo> pageData = integrationService.findTenantIntegrationInfos(tenantId, pageLink, isEdgeTemplate);
            List<IntegrationInfo> integrationInfos = pageData.getData();
            integrationInfos.forEach(integration -> {
                ObjectNode status = JacksonUtil.newObjectNode();
                status.put("success", true);
                integration.setStatus(status);
            });
            return pageData;
        }

        return integrationService.findTenantIntegrationInfosWithStats(tenantId, isEdgeTemplate, pageLink);
    }

    @Override
    public PageData<IntegrationInfo> findIntegrationInfosByTenantIdAndEdgeId(TenantId tenantId, EdgeId edgeId, PageLink pageLink) {
        PageData<IntegrationInfo> pageData = integrationService.findIntegrationInfosByTenantIdAndEdgeId(tenantId, edgeId, pageLink);

        pageData.getData().forEach(integration -> {
            ObjectNode status = JacksonUtil.newObjectNode();
            status.put("success", true);
            integration.setStatus(status);
        });

        return pageData;
    }

    @Override
    public Map<IntegrationType, IntegrationConvertersInfo> getIntegrationsConvertersInfo(TenantId tenantId) {
        Map<String, LibraryConvertersInfo> libraryConvertersInfo = converterLibraryService.getConvertersInfo();
        Map<IntegrationType, Set<ConverterType>> existingConverters = converterService.getExistingConverterTypes(tenantId);
        Map<IntegrationType, IntegrationConvertersInfo> result = new HashMap<>();
        for (IntegrationType integrationType : IntegrationType.values()) {
            Set<ConverterType> existing = existingConverters.getOrDefault(integrationType, Collections.emptySet());
            boolean hasUplink = existing.contains(ConverterType.UPLINK);
            boolean hasDownlink = existing.contains(ConverterType.DOWNLINK);

            String directory = integrationType.getDirectory();
            LibraryConvertersInfo libraryInfo = libraryConvertersInfo.getOrDefault(directory, new LibraryConvertersInfo(false, false));
            Set<String> keys = ConverterUnwrapperFactory
                    .getUnwrapper(integrationType)
                    .map(ConverterUnwrapper::getKeys)
                    .orElse(null);
            result.put(integrationType, new IntegrationConvertersInfo(
                    new ConvertersInfo(libraryInfo.uplink(), hasUplink, keys),
                    new ConvertersInfo(libraryInfo.downlink(), hasDownlink, null)
            ));
        }
        return result;
    }

}
