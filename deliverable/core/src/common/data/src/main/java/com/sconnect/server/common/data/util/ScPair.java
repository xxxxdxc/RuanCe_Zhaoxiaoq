// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.util;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ScPair<S, T> {
    private S first;
    private T second;

    public static <S, T> ScPair<S, T> of(S first, T second) {
        return new ScPair<>(first, second);
    }
}
