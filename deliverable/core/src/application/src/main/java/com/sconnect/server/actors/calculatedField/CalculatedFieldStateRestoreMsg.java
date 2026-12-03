// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import lombok.Data;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.service.cf.ctx.CalculatedFieldEntityCtxId;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldCtx;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldState;

@Data
public class CalculatedFieldStateRestoreMsg implements ToCalculatedFieldSystemMsg {

    private final CalculatedFieldEntityCtxId id;
    private final CalculatedFieldState state;
    private final TopicPartitionInfo partition;
    private final ScCallback callback;
    private CalculatedFieldCtx ctx;

    @Override
    public MsgType getMsgType() {
        return MsgType.CF_STATE_RESTORE_MSG;
    }

    @Override
    public TenantId getTenantId() {
        return id.tenantId();
    }

}
