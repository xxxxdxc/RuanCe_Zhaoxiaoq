// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification.info;

import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;

public interface RuleOriginatedNotificationInfo extends NotificationInfo {

    default CustomerId getAffectedCustomerId() {
        return null;
    }

    default UserId getAffectedUserId() {
        return null;
    }

    default TenantId getAffectedTenantId() {
        return null;
    }

}
