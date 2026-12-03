// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport;

import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.id.DeviceProfileId;
import com.sconnect.server.gen.transport.TransportProtos;

public interface TransportDeviceProfileCache {

    DeviceProfile getOrCreate(DeviceProfileId id, TransportProtos.DeviceProfileProto proto);

    DeviceProfile get(DeviceProfileId id);

    void put(DeviceProfile profile);

    DeviceProfile put(TransportProtos.DeviceProfileProto proto);

    void evict(DeviceProfileId id);

}
