// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.executors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.AbstractListeningExecutor;

@Component
public class VersionControlExecutor extends AbstractListeningExecutor {

    @Value("${versioncontrol.thread_pool_size:6}")
    private int threadPoolSize;

    @Override
    protected int getThreadPollSize() {
        return threadPoolSize;
    }
}
