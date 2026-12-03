// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.scheduler;

import com.sconnect.server.common.data.id.SchedulerEventId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.scheduler.SchedulerEvent;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.ExportableEntityDao;
import com.sconnect.server.dao.TenantEntityDao;

import java.util.UUID;

public interface SchedulerEventDao extends Dao<SchedulerEvent>, TenantEntityDao<SchedulerEvent>, ExportableEntityDao<SchedulerEventId, SchedulerEvent> {

    PageData<SchedulerEvent> findSchedulerEventsByTenantIdAndEdgeId(UUID tenantId, UUID edgeId, PageLink pageLink);

}
