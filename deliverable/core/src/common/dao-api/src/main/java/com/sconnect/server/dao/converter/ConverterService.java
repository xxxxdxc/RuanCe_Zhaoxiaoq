// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.converter;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.converter.ConverterType;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.entity.EntityDaoService;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ConverterService extends EntityDaoService {

    Converter saveConverter(Converter converter);

    Converter findConverterById(TenantId tenantId, ConverterId converterId);

    Optional<Converter> findConverterByName(TenantId tenantId, String converterName);

    ListenableFuture<Optional<Converter>> findConverterByNameAsync(TenantId tenantId, String converterName);

    ListenableFuture<Converter> findConverterByIdAsync(TenantId tenantId, ConverterId converterId);

    ListenableFuture<List<Converter>> findConvertersByIdsAsync(TenantId tenantId, List<ConverterId> converterIds);

    PageData<Converter> findTenantConverters(TenantId tenantId, IntegrationType integrationType, PageLink pageLink);

    PageData<Converter> findTenantEdgeTemplateConverters(TenantId tenantId, IntegrationType integrationType, PageLink pageLink);

    void deleteConverter(TenantId tenantId, ConverterId converterId);

    void deleteConvertersByTenantId(TenantId tenantId);

    Map<IntegrationType, Set<ConverterType>> getExistingConverterTypes(TenantId tenantId);
}
