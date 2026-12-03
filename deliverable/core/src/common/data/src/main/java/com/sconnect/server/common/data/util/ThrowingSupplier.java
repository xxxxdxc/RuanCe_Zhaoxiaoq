// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.util;

import com.sconnect.server.common.data.exception.SconnectException;

@FunctionalInterface
public interface ThrowingSupplier<T> {

    T get() throws SconnectException;

}
