// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import lombok.Builder;
import lombok.Getter;
import org.eclipse.leshan.core.request.ContentFormat;
import org.eclipse.leshan.core.response.CreateResponse;
import com.sconnect.server.transport.lwm2m.server.LwM2MOperationType;

import java.util.Map;

public class ScLwM2MCreateRequest extends AbstractScLwM2MTargetedDownlinkRequest<CreateResponse> {

    @Getter
    private final Object value;
    @Getter
    private final ContentFormat objectContentFormat;
    @Getter
    private final Map<String, Object> nodes;

    @Builder
    private ScLwM2MCreateRequest(String versionedId, long timeout, Object value, ContentFormat objectContentFormat, Map<String, Object> nodes) {
        super(versionedId, timeout);
        this.value = value;
        this.objectContentFormat = objectContentFormat;
        this.nodes = nodes;
    }

    @Override
    public LwM2MOperationType getType() {
        return LwM2MOperationType.CREATE;
    }
}
