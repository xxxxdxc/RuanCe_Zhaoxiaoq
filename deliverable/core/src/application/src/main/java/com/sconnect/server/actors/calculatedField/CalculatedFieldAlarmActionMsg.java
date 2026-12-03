// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.common.msg.queue.ScCallback;

@Data
@Builder
public class CalculatedFieldAlarmActionMsg implements ToCalculatedFieldSystemMsg {

    private final TenantId tenantId;
    private final Alarm alarm;
    private final ActionType action;
    private final ScCallback callback;

    @Override
    public MsgType getMsgType() {
        return MsgType.CF_ALARM_ACTION_MSG;
    }

}
