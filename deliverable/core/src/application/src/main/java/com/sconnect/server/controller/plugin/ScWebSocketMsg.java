// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.controller.plugin;

public interface ScWebSocketMsg<T> {

    ScWebSocketMsgType getType();

    T getMsg();

}
