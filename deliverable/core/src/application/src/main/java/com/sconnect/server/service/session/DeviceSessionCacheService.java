// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.session;

import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.gen.transport.TransportProtos.DeviceSessionsCacheEntry;

/**
 * Created by ashvayka on 29.10.18.
 */
public interface DeviceSessionCacheService {

    DeviceSessionsCacheEntry get(DeviceId deviceId);

    DeviceSessionsCacheEntry put(DeviceId deviceId, DeviceSessionsCacheEntry sessions);

}
