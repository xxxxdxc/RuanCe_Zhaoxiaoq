// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import lombok.Data;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldCtx;

@Data
public class CalculatedFieldReevaluateMsg implements ToCalculatedFieldSystemMsg {

    private final TenantId tenantId;
    private final CalculatedFieldCtx ctx;

    @Override
    public MsgType getMsgType() {
        return MsgType.CF_REEVALUATE_MSG;
    }

}
