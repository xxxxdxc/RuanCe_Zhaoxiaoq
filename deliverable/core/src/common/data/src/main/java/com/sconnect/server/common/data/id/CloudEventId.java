// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.data.id;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.UUID;

public class CloudEventId extends UUIDBased {

    private static final long serialVersionUID = 1L;

    @JsonCreator
    public CloudEventId(@JsonProperty("id") UUID id) {
        super(id);
    }

    public static CloudEventId fromString(String cloudEventId) {
        return new CloudEventId(UUID.fromString(cloudEventId));
    }
}
