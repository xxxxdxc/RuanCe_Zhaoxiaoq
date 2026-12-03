// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import com.sconnect.server.transport.lwm2m.server.ota.firmware.LwM2MClientFwOtaInfo;
import com.sconnect.server.transport.lwm2m.server.ota.software.LwM2MClientSwOtaInfo;

public interface ScLwM2MClientOtaInfoStore {

    LwM2MClientFwOtaInfo getFw(String endpoint);

    LwM2MClientSwOtaInfo getSw(String endpoint);

    void putFw(LwM2MClientFwOtaInfo info);

    void putSw(LwM2MClientSwOtaInfo info);
}
