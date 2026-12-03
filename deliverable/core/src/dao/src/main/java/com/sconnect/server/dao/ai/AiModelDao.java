// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.ai;

import com.sconnect.server.common.data.ai.AiModel;
import com.sconnect.server.common.data.id.AiModelId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.ExportableEntityDao;
import com.sconnect.server.dao.TenantEntityDao;

import java.util.Optional;
import java.util.Set;

public interface AiModelDao extends TenantEntityDao<AiModel>, ExportableEntityDao<AiModelId, AiModel> {

    Optional<AiModel> findByTenantIdAndId(TenantId tenantId, AiModelId modelId);

    boolean deleteById(TenantId tenantId, AiModelId modelId);

    Set<AiModelId> deleteByTenantId(TenantId tenantId);

    boolean deleteByTenantIdAndId(TenantId tenantId, AiModelId modelId);

}
