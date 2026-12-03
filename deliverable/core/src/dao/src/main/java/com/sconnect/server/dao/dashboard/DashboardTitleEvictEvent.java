// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.dashboard;

import lombok.Data;
import com.sconnect.server.common.data.id.DashboardId;

@Data
public class DashboardTitleEvictEvent {
    private final DashboardId key;
}
