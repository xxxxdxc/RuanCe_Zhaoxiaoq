// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.cloud;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.edge.EdgeSettings;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.kv.AttributesSaveResult;
import com.sconnect.server.common.data.kv.BaseAttributeKvEntry;
import com.sconnect.server.common.data.kv.StringDataEntry;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.tenant.TenantService;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultEdgeSettingsService implements EdgeSettingsService {

    private final AttributesService attributesService;
    private final TenantService tenantService;

    @Override
    public EdgeSettings findEdgeSettings() {
        try {
            List<Tenant> tenants = tenantService.findTenants(new PageLink(1)).getData();
            if (tenants.isEmpty()) {
                log.info("Tenant not found. Returning empty EdgeSettings!");
                return null;
            }
            TenantId tenantId = tenants.get(0).getId();
            Optional<AttributeKvEntry> attr =
                    attributesService.find(tenantId, tenantId, AttributeScope.SERVER_SCOPE, DataConstants.EDGE_SETTINGS_ATTR_KEY).get();

            if (attr.isPresent()) {
                log.trace("Found current edge settings {}", attr.get().getValueAsString());
                return JacksonUtil.fromString(attr.get().getValueAsString(), EdgeSettings.class);
            } else {
                log.trace("Edge settings not found");
                return null;
            }
        } catch (Exception e) {
            log.error("Fetching edge settings failed", e);
            throw new RuntimeException("Fetching edge settings failed", e);
        }
    }

    @Override
    public ListenableFuture<AttributesSaveResult> saveEdgeSettings(TenantId tenantId, EdgeSettings edgeSettings) {
        StringDataEntry dataEntry = new StringDataEntry(DataConstants.EDGE_SETTINGS_ATTR_KEY, JacksonUtil.toString(edgeSettings));
        BaseAttributeKvEntry edgeSettingAttr = new BaseAttributeKvEntry(dataEntry, System.currentTimeMillis());
        List<AttributeKvEntry> attributes = Collections.singletonList(edgeSettingAttr);

        return attributesService.save(tenantId, tenantId, AttributeScope.SERVER_SCOPE, attributes);
    }

}
