// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.rule.engine;

import lombok.Data;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToDeviceActorNotificationMsg;

@Data
public class DeviceDeleteMsg implements ToDeviceActorNotificationMsg {

    private static final long serialVersionUID = 4679029228395462172L;

    private final TenantId tenantId;
    private final DeviceId deviceId;

    @Override
    public MsgType getMsgType() {
        return MsgType.DEVICE_DELETE_TO_DEVICE_ACTOR_MSG;
    }
}
