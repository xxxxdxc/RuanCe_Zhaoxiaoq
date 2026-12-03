// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.common.util;

@FunctionalInterface
public interface ScBiFunction<T, U, R> {
    R apply(T t, U u) throws Exception;
}
