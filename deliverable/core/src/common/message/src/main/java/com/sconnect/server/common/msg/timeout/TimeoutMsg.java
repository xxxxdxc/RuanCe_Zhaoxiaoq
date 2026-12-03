// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.timeout;

import lombok.Data;
import com.sconnect.server.common.msg.ScActorMsg;

/**
 * @author Andrew Shvayka
 */
@Data
public abstract class TimeoutMsg<T> implements ScActorMsg {
    private final T id;
    private final long timeout;
}
