// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification.targets;

public interface NotificationRecipient {

    Object getId();

    String getTitle();

    default String getFirstName() {
        return null;
    }

    default String getLastName() {
        return null;
    }

    default String getEmail() {
        return null;
    }

}
