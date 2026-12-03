// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.model.sql;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.wl.WhiteLabelingType;

import java.io.Serializable;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class WhiteLabelingCompositeKey implements Serializable {

    private UUID tenantId;
    private UUID customerId;
    private WhiteLabelingType type;

    public WhiteLabelingCompositeKey(TenantId tenantId, WhiteLabelingType type) {
        this(tenantId, null, type);
    }

    public WhiteLabelingCompositeKey(TenantId tenantId, CustomerId customerId, WhiteLabelingType type) {
        this.tenantId = tenantId.getId();
        this.customerId = customerId != null ? customerId.getId() : EntityId.NULL_UUID;
        this.type = type;
    }
}
