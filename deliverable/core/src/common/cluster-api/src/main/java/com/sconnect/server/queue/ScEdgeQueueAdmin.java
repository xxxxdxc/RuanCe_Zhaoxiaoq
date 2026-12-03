// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue;

public interface ScEdgeQueueAdmin extends ScQueueAdmin {

    void syncEdgeNotificationsOffsets(String fatGroupId, String newGroupId);

}
