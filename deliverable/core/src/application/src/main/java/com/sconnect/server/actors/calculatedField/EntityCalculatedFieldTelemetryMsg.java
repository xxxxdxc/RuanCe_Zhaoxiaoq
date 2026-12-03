// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import lombok.Data;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.gen.transport.TransportProtos.CalculatedFieldTelemetryMsgProto;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldCtx;

import java.util.List;

@Data
public class EntityCalculatedFieldTelemetryMsg implements ToCalculatedFieldSystemMsg {

    private final TenantId tenantId;
    private final EntityId entityId;
    private final CalculatedFieldTelemetryMsgProto proto;
    // Both lists are effectively immutable in CalculatedFieldManagerMessageProcessor and must stay so.
    private final List<CalculatedFieldCtx> entityIdFields;
    private final List<CalculatedFieldCtx> profileIdFields;
    private final ScCallback callback;

    public EntityCalculatedFieldTelemetryMsg(CalculatedFieldTelemetryMsg msg,
                                             List<CalculatedFieldCtx> entityIdFields,
                                             List<CalculatedFieldCtx> profileIdFields,
                                             ScCallback callback) {
        this.tenantId = msg.getTenantId();
        this.entityId = msg.getEntityId();
        this.proto = msg.getProto();
        this.entityIdFields = entityIdFields;
        this.profileIdFields = profileIdFields;
        this.callback = callback;
    }

    @Override
    public MsgType getMsgType() {
        return MsgType.CF_ENTITY_TELEMETRY_MSG;
    }
}
