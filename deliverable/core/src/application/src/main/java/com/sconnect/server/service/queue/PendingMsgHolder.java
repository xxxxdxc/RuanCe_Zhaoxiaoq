// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue;

import lombok.Getter;
import lombok.Setter;

public class PendingMsgHolder<T> {
    @Getter @Setter
    private volatile T msg;
}
