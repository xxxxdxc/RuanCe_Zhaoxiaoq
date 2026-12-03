// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.util;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ScTriple<S, T, C> {

    private S first;
    private T second;
    private C third;

    public static <S, T, C> ScTriple<S, T, C> of(S first, T second, C third) {
        return new ScTriple<>(first, second, third);
    }

}