// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;
import lombok.Data;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.util.ProtoUtils;
import com.sconnect.server.gen.transport.TransportProtos.EntityActionEventProto;

@Data
@Builder
public class CalculatedFieldEntityActionEventMsg implements ToCalculatedFieldSystemMsg {

    private final TenantId tenantId;
    private final EntityId entityId;
    private final JsonNode entity;
    private final ActionType action;
    private final ScCallback callback;

    public static CalculatedFieldEntityActionEventMsg fromProto(EntityActionEventProto proto,
                                                                ScCallback callback) {
        return CalculatedFieldEntityActionEventMsg.builder()
                .tenantId((TenantId) ProtoUtils.fromProto(proto.getTenantId()))
                .entityId(ProtoUtils.fromProto(proto.getEntityId()))
                .entity(JacksonUtil.toJsonNode(proto.getEntity()))
                .action(ActionType.valueOf(proto.getAction()))
                .callback(callback)
                .build();
    }

    @Override
    public MsgType getMsgType() {
        return MsgType.CF_ENTITY_ACTION_EVENT_MSG;
    }

}
