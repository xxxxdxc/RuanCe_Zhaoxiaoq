// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.AssetTypeFilter;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.List;

public class AssetTypeQueryProcessor extends AbstractEntityProfileQueryProcessor<AssetTypeFilter> {

    public AssetTypeQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (AssetTypeFilter) query.getEntityFilter(), EntityType.ASSET);
    }

    @Override
    protected String getEntityNameFilter(AssetTypeFilter filter) {
        return filter.getAssetNameFilter();
    }

    @Override
    protected List<String> getProfileNames(AssetTypeFilter filter) {
        return filter.getAssetTypes();
    }

    @Override
    protected EntityType getProfileEntityType() {
        return EntityType.ASSET_PROFILE;
    }

}
