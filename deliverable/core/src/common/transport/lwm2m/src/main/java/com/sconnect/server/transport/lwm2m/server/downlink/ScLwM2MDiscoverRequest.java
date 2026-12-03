// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import lombok.Builder;
import org.eclipse.leshan.core.response.DiscoverResponse;
import com.sconnect.server.transport.lwm2m.server.LwM2MOperationType;

public class ScLwM2MDiscoverRequest extends AbstractScLwM2MTargetedDownlinkRequest<DiscoverResponse> {

    @Builder
    private ScLwM2MDiscoverRequest(String versionedId, long timeout) {
        super(versionedId, timeout);
    }

    @Override
    public LwM2MOperationType getType() {
        return LwM2MOperationType.DISCOVER;
    }



}
