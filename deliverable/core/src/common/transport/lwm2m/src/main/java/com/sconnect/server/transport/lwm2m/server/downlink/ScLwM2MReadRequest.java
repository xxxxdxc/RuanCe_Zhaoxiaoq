// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import lombok.Builder;
import org.eclipse.leshan.core.request.ContentFormat;
import org.eclipse.leshan.core.response.ReadResponse;
import com.sconnect.server.transport.lwm2m.server.LwM2MOperationType;

import java.util.Optional;

public class ScLwM2MReadRequest extends AbstractScLwM2MTargetedDownlinkRequest<ReadResponse> implements HasContentFormat {

    private final Optional<ContentFormat> requestContentFormat;

    @Builder
    private ScLwM2MReadRequest(String versionedId, long timeout, ContentFormat requestContentFormat) {
        super(versionedId, timeout);
        this.requestContentFormat = Optional.ofNullable(requestContentFormat);
    }

    @Override
    public LwM2MOperationType getType() {
        return LwM2MOperationType.READ;
    }


    @Override
    public Optional<ContentFormat> getRequestContentFormat() {
        return this.requestContentFormat;
    }
}
