// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.cloud;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.edge.EdgeSettings;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.AttributesSaveResult;

/**
 * Reads and writes the Edge settings that the cloud side keeps for this Edge instance.
 */
public interface EdgeSettingsService {

    EdgeSettings findEdgeSettings();

    ListenableFuture<AttributesSaveResult> saveEdgeSettings(TenantId tenantId, EdgeSettings edgeSettings);

}
