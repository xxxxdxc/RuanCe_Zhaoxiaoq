// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.alarm;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;

public interface AlarmModificationRequest {

    TenantId getTenantId();

    AlarmSeverity getSeverity();

    long getStartTs();

    long getEndTs();

    void setStartTs(long startTs);

    void setEndTs(long endTs);

    UserId getUserId();
}
