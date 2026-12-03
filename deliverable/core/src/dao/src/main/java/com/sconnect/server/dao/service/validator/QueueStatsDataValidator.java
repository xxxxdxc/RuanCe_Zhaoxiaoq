// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.service.validator;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.queue.QueueStats;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.exception.DataValidationException;

@Component
public class QueueStatsDataValidator extends DataValidator<QueueStats> {

    @Override
    protected void validateDataImpl(TenantId tenantId, QueueStats queueStats) {
        if (queueStats.getTenantId() == null) {
            throw new DataValidationException("Tenant id should be specified!.");
        }
        if (queueStats.getQueueName() == null) {
            throw new DataValidationException("Queue name should be specified!.");
        }
        if (StringUtils.isEmpty(queueStats.getServiceId())) {
            throw new DataValidationException("Service id should be specified!.");
        }
    }
}
