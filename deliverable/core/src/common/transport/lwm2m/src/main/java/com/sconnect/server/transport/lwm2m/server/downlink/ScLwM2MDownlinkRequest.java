// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.downlink;

import com.sconnect.server.transport.lwm2m.server.LwM2MOperationType;

public interface ScLwM2MDownlinkRequest<T> {

    LwM2MOperationType getType();

    long getTimeout();

}
