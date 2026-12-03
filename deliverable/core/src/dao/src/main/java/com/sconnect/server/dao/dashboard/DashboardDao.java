// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.dashboard;

import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.ExportableCustomerEntityDao;
import com.sconnect.server.dao.TenantEntityDao;

import java.util.List;
import java.util.UUID;

/**
 * The Interface DashboardDao.
 */
public interface DashboardDao extends Dao<Dashboard>, TenantEntityDao<Dashboard>, ExportableCustomerEntityDao<Dashboard, DashboardId> {

    /**
     * Save or update dashboard object
     *
     * @param dashboard the dashboard object
     * @return saved dashboard object
     */
    Dashboard save(TenantId tenantId, Dashboard dashboard);

    List<Dashboard> findByTenantIdAndTitle(UUID tenantId, String title);

    PageData<DashboardId> findIdsByTenantId(TenantId tenantId, PageLink pageLink);

    Long countDashboards();

    PageData<DashboardId> findAllIds(PageLink pageLink);

    void replacePatternInAllDashboardsConfigurations(String pattern, String replacement);

    Long countScadaDashboards();

    void replaceWidgetTypeFullFqn(String oldLink, String newLink);

    void setTrendzWidgetsTypeLatestBySystemFqn(String systemFqn);

}
