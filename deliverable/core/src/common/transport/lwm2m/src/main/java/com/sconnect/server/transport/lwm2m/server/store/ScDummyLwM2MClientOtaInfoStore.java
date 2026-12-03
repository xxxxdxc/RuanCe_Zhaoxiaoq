// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import com.sconnect.server.transport.lwm2m.server.ota.firmware.LwM2MClientFwOtaInfo;
import com.sconnect.server.transport.lwm2m.server.ota.software.LwM2MClientSwOtaInfo;

public class ScDummyLwM2MClientOtaInfoStore implements ScLwM2MClientOtaInfoStore {

    @Override
    public LwM2MClientFwOtaInfo getFw(String endpoint) {
        return null;
    }

    @Override
    public LwM2MClientSwOtaInfo getSw(String endpoint) {
        return null;
    }

    @Override
    public void putFw(LwM2MClientFwOtaInfo info) {

    }

    @Override
    public void putSw(LwM2MClientSwOtaInfo info) {

    }
}
