// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api;

import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.msg.ScMsgType;

import java.util.List;
import java.util.UUID;

public interface CalculatedFieldSystemAwareRequest {

    List<CalculatedFieldId> getPreviousCalculatedFieldIds();

    UUID getScMsgId();

    ScMsgType getScMsgType();

}
