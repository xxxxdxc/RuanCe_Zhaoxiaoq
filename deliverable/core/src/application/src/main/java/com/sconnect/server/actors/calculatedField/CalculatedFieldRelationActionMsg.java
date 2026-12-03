// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import lombok.Data;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldCtx;

@Data
public class CalculatedFieldRelationActionMsg implements ToCalculatedFieldSystemMsg {

    private final TenantId tenantId;
    private final EntityId relatedEntityId;
    private final ActionType action;
    private final CalculatedFieldCtx calculatedField;
    private final ScCallback callback;

    public CalculatedFieldRelationActionMsg(TenantId tenantId,
                                            EntityId relatedEntityId, ActionType action,
                                            CalculatedFieldCtx calculatedField,
                                            ScCallback callback) {
        this.tenantId = tenantId;
        this.relatedEntityId = relatedEntityId;
        this.action = action;
        this.calculatedField = calculatedField;
        this.callback = callback;
    }

    @Override
    public MsgType getMsgType() {
        return MsgType.CF_RELATION_ACTION_MSG;
    }

}
