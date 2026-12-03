// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.controller.plugin;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ScWebSocketTextMsg implements ScWebSocketMsg<String> {

    private final String value;

    @Override
    public ScWebSocketMsgType getType() {
        return ScWebSocketMsgType.TEXT;
    }

    @Override
    public String getMsg() {
        return value;
    }
}
