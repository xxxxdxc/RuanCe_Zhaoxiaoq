// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf.ctx.state.geofencing;

public interface ScheduledRefreshSupported {

    void resetScheduledRefreshTs();

    long getLastScheduledRefreshTs();

    void updateScheduledRefreshTs();

}
