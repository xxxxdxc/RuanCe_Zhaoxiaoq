// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.notification.sub;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.id.NotificationRequestId;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationRequestUpdate {
    private NotificationRequestId notificationRequestId;
    private boolean deleted;
}
