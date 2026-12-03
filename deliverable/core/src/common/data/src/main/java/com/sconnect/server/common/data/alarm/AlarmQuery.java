// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.alarm;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.page.TimePageLink;

@Data
@Builder
@AllArgsConstructor
public class AlarmQuery {

    private EntityId affectedEntityId;
    private TimePageLink pageLink;
    private AlarmSearchStatus searchStatus;
    private AlarmStatus status;
    private UserId assigneeId;
    @Deprecated
    private Boolean fetchOriginator;

}
