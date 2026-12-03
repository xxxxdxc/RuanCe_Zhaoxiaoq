// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.resource;

import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.ResourceExportData;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceDeleteResult;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.lwm2m.LwM2mObject;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.widget.WidgetTypeDetails;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;

public interface ScResourceService {

    default ScResourceInfo save(ScResource entity) throws SconnectException {
        return save(entity, null);
    }

    ScResourceInfo save(ScResource entity, SecurityUser user) throws SconnectException;

    ScResourceDeleteResult delete(ScResourceInfo entity, boolean force, User user);

    List<LwM2mObject> findLwM2mObject(TenantId tenantId,
                                      String sortOrder,
                                      String sortProperty,
                                      String[] objectIds);

    List<LwM2mObject> findLwM2mObjectPage(TenantId tenantId,
                                          String sortProperty,
                                          String sortOrder,
                                          PageLink pageLink);

    List<ResourceExportData> exportResources(Dashboard dashboard, SecurityUser user) throws SconnectException;

    List<ResourceExportData> exportResources(WidgetTypeDetails widgetTypeDetails, SecurityUser user) throws SconnectException;

    void importResources(List<ResourceExportData> resources, SecurityUser user) throws Exception;

}
