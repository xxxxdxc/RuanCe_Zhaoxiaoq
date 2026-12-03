// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink.composite;

import lombok.Getter;
import com.sconnect.server.transport.lwm2m.server.downlink.HasVersionedIds;
import com.sconnect.server.transport.lwm2m.server.downlink.ScLwM2MDownlinkRequest;

public abstract class AbstractScLwM2MTargetedDownlinkCompositeRequest<T> implements ScLwM2MDownlinkRequest<T>, HasVersionedIds {

    @Getter
    private final String [] versionedIds;
    @Getter
    private final long timeout;

    public AbstractScLwM2MTargetedDownlinkCompositeRequest(String [] versionedIds, long timeout) {
        this.versionedIds = versionedIds;
        this.timeout = timeout;
    }

}
