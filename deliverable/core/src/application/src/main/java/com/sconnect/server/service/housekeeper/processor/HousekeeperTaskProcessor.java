// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.housekeeper.processor;

import org.springframework.beans.factory.annotation.Autowired;
import com.sconnect.server.common.data.housekeeper.HousekeeperTask;
import com.sconnect.server.common.data.housekeeper.HousekeeperTaskType;
import com.sconnect.server.common.msg.housekeeper.HousekeeperClient;

import java.util.concurrent.Future;

public abstract class HousekeeperTaskProcessor<T extends HousekeeperTask> {

    @Autowired
    protected HousekeeperClient housekeeperClient;

    public abstract void process(T task) throws Exception;

    public abstract HousekeeperTaskType getTaskType();

    public <V> V wait(Future<V> future) throws Exception {
        try {
            return future.get(); // will be interrupted after taskProcessingTimeout
        } catch (InterruptedException e) {
            future.cancel(true); // interrupting the underlying task
            throw e;
        }
    }

}
