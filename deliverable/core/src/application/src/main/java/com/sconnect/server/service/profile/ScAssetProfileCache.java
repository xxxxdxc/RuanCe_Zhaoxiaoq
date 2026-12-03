// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.profile;

import com.sconnect.rule.engine.api.RuleEngineAssetProfileCache;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.id.AssetId;
import com.sconnect.server.common.data.id.AssetProfileId;
import com.sconnect.server.common.data.id.TenantId;

public interface ScAssetProfileCache extends RuleEngineAssetProfileCache {

    void evict(TenantId tenantId, AssetProfileId id);

    void evict(TenantId tenantId, AssetId id);

    AssetProfile find(AssetProfileId assetProfileId);

    AssetProfile findOrCreateAssetProfile(TenantId tenantId, String assetType);
}
