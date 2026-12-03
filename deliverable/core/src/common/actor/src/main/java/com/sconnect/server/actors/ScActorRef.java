// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import com.sconnect.server.common.msg.ScActorMsg;

public interface ScActorRef {

    ScActorId getActorId();

    void tell(ScActorMsg actorMsg);

    void tellWithHighPriority(ScActorMsg actorMsg);

}
