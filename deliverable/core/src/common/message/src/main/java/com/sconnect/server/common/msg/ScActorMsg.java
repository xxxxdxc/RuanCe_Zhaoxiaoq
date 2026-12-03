// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg;

/**
 * Created by ashvayka on 15.03.18.
 */
public interface ScActorMsg {

    MsgType getMsgType();

    /**
     * Executed when the target ScActor is stopped or destroyed.
     * For example, rule node failed to initialize or removed from rule chain.
     * Implementation should cleanup the resources.
     */
    default void onScActorStopped(ScActorStopReason reason) {
    }

}
