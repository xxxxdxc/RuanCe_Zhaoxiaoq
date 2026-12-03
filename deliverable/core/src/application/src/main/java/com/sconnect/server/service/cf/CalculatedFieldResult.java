// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;
import java.util.Objects;

public interface CalculatedFieldResult {

    ScMsg toScMsg(EntityId entityId, String cfName, List<CalculatedFieldId> cfIds);

    String stringValue();

    boolean isEmpty();

    default JsonElement toJsonElement() {
        return JsonParser.parseString(Objects.requireNonNull(stringValue()));
    }

}
