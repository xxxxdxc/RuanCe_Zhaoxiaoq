// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import lombok.Builder;
import lombok.Getter;
import org.eclipse.leshan.core.response.WriteAttributesResponse;
import com.sconnect.server.common.data.device.profile.lwm2m.ObjectAttributes;
import com.sconnect.server.transport.lwm2m.server.LwM2MOperationType;

public class ScLwM2MWriteAttributesRequest extends AbstractScLwM2MTargetedDownlinkRequest<WriteAttributesResponse> {

    @Getter
    private final ObjectAttributes attributes;

    @Builder
    private ScLwM2MWriteAttributesRequest(String versionedId, long timeout, ObjectAttributes attributes) {
        super(versionedId, timeout);
        this.attributes = attributes;
    }

    @Override
    public LwM2MOperationType getType() {
        return LwM2MOperationType.WRITE_ATTRIBUTES;
    }



}
