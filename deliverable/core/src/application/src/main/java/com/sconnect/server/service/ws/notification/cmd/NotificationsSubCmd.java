// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.notification.cmd;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.notification.NotificationType;
import com.sconnect.server.service.ws.WsCmd;
import com.sconnect.server.service.ws.WsCmdType;

import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationsSubCmd implements WsCmd {
    private int cmdId;
    private int limit;
    private Set<NotificationType> types;

    @Override
    public WsCmdType getType() {
        return WsCmdType.NOTIFICATIONS;
    }
}
