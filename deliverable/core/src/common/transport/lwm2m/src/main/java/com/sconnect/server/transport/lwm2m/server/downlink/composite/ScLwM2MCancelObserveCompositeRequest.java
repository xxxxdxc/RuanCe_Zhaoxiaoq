// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink.composite;

import lombok.Builder;
import com.sconnect.server.transport.lwm2m.server.LwM2MOperationType;

public class ScLwM2MCancelObserveCompositeRequest extends AbstractScLwM2MTargetedDownlinkCompositeRequest {

    @Builder
    private ScLwM2MCancelObserveCompositeRequest(String [] versionedIds, long timeout) {
        super(versionedIds, timeout);
    }

    @Override
    public LwM2MOperationType getType() {
        return LwM2MOperationType.OBSERVE_COMPOSITE_CANCEL;
    }
}
