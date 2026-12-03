// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.aware;

import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.msg.ScActorMsg;

public interface DeviceAwareMsg extends ScActorMsg {

    DeviceId getDeviceId();
}
