// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.cloud;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class DefaultCloudSynchronizationManager implements CloudSynchronizationManager {

    private final ThreadLocal<Boolean> sync = new ThreadLocal<>();

    @Override
    public ThreadLocal<Boolean> getSync() {
        return sync;
    }

    @Override
    public boolean isSync() {
        Boolean sync = this.sync.get();
        return sync != null && sync;
    }

}
