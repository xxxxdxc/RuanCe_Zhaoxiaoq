// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.edgequery;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.sconnect.server.common.data.ObjectType;

public interface EdgeQueryObject {

    @JsonIgnore
    String stringKey();

    @JsonIgnore
    Long version();

    @JsonIgnore
    ObjectType type();

}
