// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import lombok.Builder;
import com.sconnect.server.transport.lwm2m.server.LwM2MOperationType;

public class ScLwM2MCancelObserveRequest extends AbstractScLwM2MTargetedDownlinkRequest<Integer> {

    @Builder
    private ScLwM2MCancelObserveRequest(String versionedId, long timeout) {
        super(versionedId, timeout);
    }

    @Override
    public LwM2MOperationType getType() {
        return LwM2MOperationType.OBSERVE_CANCEL;
    }



}
