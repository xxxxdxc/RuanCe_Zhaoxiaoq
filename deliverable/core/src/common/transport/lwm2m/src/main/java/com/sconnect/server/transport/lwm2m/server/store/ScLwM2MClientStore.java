// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;

import java.util.Set;

public interface ScLwM2MClientStore {

    LwM2mClient get(String endpoint);

    Set<LwM2mClient> getAll();

    void put(LwM2mClient client);

    void remove(String endpoint);
}
