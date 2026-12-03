// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.coapserver;

import java.net.InetSocketAddress;
import java.util.Objects;

public record ScCoapDtlsSessionKey(InetSocketAddress peerAddress, String credentials) {

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ScCoapDtlsSessionKey that = (ScCoapDtlsSessionKey) o;
        return Objects.equals(peerAddress, that.peerAddress) &&
                Objects.equals(credentials, that.credentials);
    }
}

