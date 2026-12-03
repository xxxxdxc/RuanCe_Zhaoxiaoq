// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.housekeeper;

import com.sconnect.server.common.data.housekeeper.HousekeeperTask;

public interface HousekeeperClient {

    void submitTask(HousekeeperTask task);

}
