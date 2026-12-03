// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport;

import lombok.Getter;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.queue.discovery.event.ScApplicationEvent;

public final class DeviceProfileUpdatedEvent extends ScApplicationEvent {

    @Getter
    private final DeviceProfile deviceProfile;

    public DeviceProfileUpdatedEvent(DeviceProfile deviceProfile) {
        super(new Object());
        this.deviceProfile = deviceProfile;
    }
}
