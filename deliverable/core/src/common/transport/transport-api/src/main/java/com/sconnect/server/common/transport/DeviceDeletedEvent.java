// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport;

import lombok.Getter;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.queue.discovery.event.ScApplicationEvent;

import java.io.Serial;

public final class DeviceDeletedEvent extends ScApplicationEvent {

    @Serial
    private static final long serialVersionUID = -7453664970966733857L;

    @Getter
    private final DeviceId deviceId;

    public DeviceDeletedEvent(DeviceId deviceId) {
        super(new Object());
        this.deviceId = deviceId;
    }

}
