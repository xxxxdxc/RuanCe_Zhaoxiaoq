// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring.data.cmd;

import lombok.Data;
import com.sconnect.server.common.data.query.EntityDataQuery;

@Data
public class EntityDataCmd {

    private int cmdId;
    private EntityDataQuery query;
    private LatestValueCmd latestCmd;

}
