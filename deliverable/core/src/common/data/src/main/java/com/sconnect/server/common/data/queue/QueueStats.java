// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.queue;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.server.common.data.BaseData;
import com.sconnect.server.common.data.HasTenantId;
import com.sconnect.server.common.data.id.QueueStatsId;
import com.sconnect.server.common.data.id.TenantId;

@EqualsAndHashCode(callSuper = true)
@Data
public class QueueStats extends BaseData<QueueStatsId> implements HasTenantId {
    private TenantId tenantId;
    private String queueName;
    private String serviceId;

    public QueueStats() {
    }

    public QueueStats(QueueStatsId id) {
        super(id);
    }

}
