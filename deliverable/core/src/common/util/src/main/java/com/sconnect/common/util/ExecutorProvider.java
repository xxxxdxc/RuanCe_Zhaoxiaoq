// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.common.util;

import java.util.concurrent.ScheduledExecutorService;

public interface ExecutorProvider {

    ScheduledExecutorService getExecutor();
}
