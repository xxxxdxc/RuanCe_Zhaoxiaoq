// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.cf;

import lombok.Data;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ToCalculatedFieldSystemMsg;

@Data
public class CalculatedFieldCacheInitMsg implements ToCalculatedFieldSystemMsg {

    private final TenantId tenantId;

    @Override
    public MsgType getMsgType() {
        return MsgType.CF_CACHE_INIT_MSG;
    }

}
