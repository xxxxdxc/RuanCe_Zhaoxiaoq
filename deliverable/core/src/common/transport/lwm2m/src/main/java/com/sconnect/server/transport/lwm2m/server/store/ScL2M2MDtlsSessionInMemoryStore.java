// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import com.sconnect.server.transport.lwm2m.secure.ScX509DtlsSessionInfo;

import java.util.concurrent.ConcurrentHashMap;

public class ScL2M2MDtlsSessionInMemoryStore implements ScLwM2MDtlsSessionStore {

    private final ConcurrentHashMap<String, ScX509DtlsSessionInfo> store = new ConcurrentHashMap<>();

    @Override
    public void put(String endpoint, ScX509DtlsSessionInfo msg) {
        store.put(endpoint, msg);
    }

    @Override
    public ScX509DtlsSessionInfo get(String endpoint) {
        return store.get(endpoint);
    }

    @Override
    public void remove(String endpoint) {
        store.remove(endpoint);
    }
}
