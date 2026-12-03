// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.cloud;

import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEventActionType;

import java.util.UUID;

public interface CloudEventDao extends TsKvCloudEventDao {

    long countEventsByTenantIdAndEntityIdAndActionAndTypeAndStartTimeAndEndTime(UUID tenantId,
                                                                                UUID entityId,
                                                                                CloudEventType cloudEventType,
                                                                                EdgeEventActionType cloudEventAction,
                                                                                Long startTime,
                                                                                Long endTime);

}
