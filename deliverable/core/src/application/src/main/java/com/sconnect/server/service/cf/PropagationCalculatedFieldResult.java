// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.util.CollectionsUtil;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

@Data
@Builder
public final class PropagationCalculatedFieldResult implements CalculatedFieldResult {

    private final List<EntityId> entityIds;
    private final TelemetryCalculatedFieldResult result;

    @Override
    public ScMsg toScMsg(EntityId entityId, String cfName, List<CalculatedFieldId> cfIds) {
        return result.toScMsg(entityId, cfName, cfIds);
    }

    @Override
    public String stringValue() {
        return result.stringValue();
    }

    @Override
    public boolean isEmpty() {
        return CollectionsUtil.isEmpty(entityIds) || result.isEmpty();
    }

}
