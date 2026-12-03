// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.app;

import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ScActorMsg;

public class AppInitMsg implements ScActorMsg {

    @Override
    public MsgType getMsgType() {
        return MsgType.APP_INIT_MSG;
    }
}
