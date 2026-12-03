// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;


import com.sconnect.server.transport.lwm2m.secure.ScX509DtlsSessionInfo;

public interface ScLwM2MDtlsSessionStore {

    void put(String endpoint, ScX509DtlsSessionInfo msg);

    ScX509DtlsSessionInfo get(String endpoint);

    void remove(String endpoint);

}
