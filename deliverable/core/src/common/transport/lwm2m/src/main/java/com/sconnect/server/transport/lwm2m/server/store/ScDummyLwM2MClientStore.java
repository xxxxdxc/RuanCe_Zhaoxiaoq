// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;

import java.util.Collections;
import java.util.Set;

public class ScDummyLwM2MClientStore implements ScLwM2MClientStore {
    @Override
    public LwM2mClient get(String endpoint) {
        return null;
    }

    @Override
    public Set<LwM2mClient> getAll() {
        return Collections.emptySet();
    }

    @Override
    public void put(LwM2mClient client) {

    }

    @Override
    public void remove(String endpoint) {

    }
}
