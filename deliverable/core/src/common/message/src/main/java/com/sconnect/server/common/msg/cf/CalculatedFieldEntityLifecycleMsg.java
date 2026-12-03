// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.cf;

import lombok.Data;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;

@Data
public class CalculatedFieldEntityLifecycleMsg implements ToCalculatedFieldSystemMsg {

    private final TenantId tenantId;
    private final ComponentLifecycleMsg data;

    @Override
    public MsgType getMsgType() {
        return MsgType.CF_ENTITY_LIFECYCLE_MSG;
    }
}
