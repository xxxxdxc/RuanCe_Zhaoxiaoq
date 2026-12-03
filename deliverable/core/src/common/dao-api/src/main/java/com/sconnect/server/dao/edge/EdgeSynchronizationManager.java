// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.edge;

import com.sconnect.server.common.data.id.EdgeId;

public interface EdgeSynchronizationManager {

    ThreadLocal<EdgeId> getEdgeId();
}
