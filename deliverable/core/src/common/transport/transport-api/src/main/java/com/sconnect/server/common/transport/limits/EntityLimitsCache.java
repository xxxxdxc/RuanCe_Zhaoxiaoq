// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.limits;

public interface EntityLimitsCache {

    boolean get(EntityLimitKey key);

    void put(EntityLimitKey key, boolean value);

}
