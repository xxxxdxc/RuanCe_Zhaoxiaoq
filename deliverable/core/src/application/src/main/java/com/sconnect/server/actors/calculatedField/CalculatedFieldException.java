// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;
import lombok.Getter;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldCtx;

import java.util.UUID;

@Getter
@Builder
public class CalculatedFieldException extends Exception {

    private final CalculatedFieldCtx ctx;
    private final EntityId eventEntity;
    private final UUID msgId;
    private final String msgType;
    private JsonNode arguments;
    private String errorMessage;
    private Exception cause;

}
