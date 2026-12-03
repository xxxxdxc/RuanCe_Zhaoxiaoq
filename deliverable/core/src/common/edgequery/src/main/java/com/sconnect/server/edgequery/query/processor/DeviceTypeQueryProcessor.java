// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.DeviceTypeFilter;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.List;

public class DeviceTypeQueryProcessor extends AbstractEntityProfileQueryProcessor<DeviceTypeFilter> {

    public DeviceTypeQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (DeviceTypeFilter) query.getEntityFilter(), EntityType.DEVICE);
    }

    @Override
    protected String getEntityNameFilter(DeviceTypeFilter filter) {
        return filter.getDeviceNameFilter();
    }

    @Override
    protected List<String> getProfileNames(DeviceTypeFilter filter) {
        return filter.getDeviceTypes();
    }

    @Override
    protected EntityType getProfileEntityType() {
        return EntityType.DEVICE_PROFILE;
    }

}
