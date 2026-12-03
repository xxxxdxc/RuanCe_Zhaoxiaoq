// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.cf.configuration.OutputStrategy;
import com.sconnect.server.common.data.cf.configuration.OutputType;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ScMsgMetaData;

import java.util.List;

import static com.sconnect.server.common.data.DataConstants.CF_NAME_METADATA_KEY;
import static com.sconnect.server.common.data.DataConstants.SCOPE;

@Data
@Builder
public final class TelemetryCalculatedFieldResult implements CalculatedFieldResult {

    private final OutputType type;
    private final AttributeScope scope;
    private final OutputStrategy outputStrategy;
    private final JsonNode result;

    public static final TelemetryCalculatedFieldResult EMPTY = TelemetryCalculatedFieldResult.builder().result(null).build();

    @Override
    public ScMsg toScMsg(EntityId entityId, String cfName, List<CalculatedFieldId> cfIds) {
        ScMsgType msgType = switch (type) {
            case ATTRIBUTES -> ScMsgType.POST_ATTRIBUTES_REQUEST;
            case TIME_SERIES -> ScMsgType.POST_TELEMETRY_REQUEST;
        };
        ScMsgMetaData metaData = new ScMsgMetaData();
        metaData.putValue(CF_NAME_METADATA_KEY, cfName);
        if (OutputType.ATTRIBUTES == type) {
            metaData.putValue(SCOPE, scope.name());
        }
        return ScMsg.newMsg()
                .type(msgType)
                .originator(entityId)
                .previousCalculatedFieldIds(cfIds)
                .data(stringValue())
                .metaData(metaData)
                .build();
    }

    @Override
    public String stringValue() {
        return result == null ? null : result.toString();
    }

    @Override
    public boolean isEmpty() {
        return result == null || result.isMissingNode() || result.isNull() ||
                (result.isObject() && result.isEmpty()) ||
                (result.isArray() && result.isEmpty()) ||
                (result.isTextual() && result.asText().isEmpty());
    }

}
