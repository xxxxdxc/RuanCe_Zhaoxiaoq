// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import lombok.Getter;

public abstract class AbstractScLwM2MTargetedDownlinkRequest<T> implements ScLwM2MDownlinkRequest<T>, HasVersionedId {

    @Getter
    private final String versionedId;
    @Getter
    private final long timeout;

    public AbstractScLwM2MTargetedDownlinkRequest(String versionedId, long timeout) {
        this.versionedId = versionedId;
        this.timeout = timeout;
    }

}
