// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache.resourceInfo;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.id.ScResourceId;

import java.io.Serial;
import java.io.Serializable;

@Getter
@EqualsAndHashCode
@RequiredArgsConstructor
@Builder
public class ResourceInfoCacheKey implements Serializable {

    @Serial
    private static final long serialVersionUID = 2100510964692846992L;

    private final ScResourceId scResourceId;

    @Override
    public String toString() {
        return scResourceId.toString();
    }

}
