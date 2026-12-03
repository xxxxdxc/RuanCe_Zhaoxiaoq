// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import lombok.Builder;
import lombok.Getter;
import com.sconnect.server.transport.lwm2m.server.LwM2MOperationType;

public class ScLwM2MCancelAllRequest implements ScLwM2MDownlinkRequest<Integer> {

    @Getter
    private final long timeout;

    @Builder
    private ScLwM2MCancelAllRequest(long timeout) {
        this.timeout = timeout;
    }

    @Override
    public LwM2MOperationType getType() {
        return LwM2MOperationType.OBSERVE_CANCEL_ALL;
    }

}
