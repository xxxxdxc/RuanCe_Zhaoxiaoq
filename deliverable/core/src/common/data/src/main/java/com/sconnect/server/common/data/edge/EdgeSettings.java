// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.data.edge;

import lombok.Data;

@Data
public class EdgeSettings {

    private String edgeId;
    private String tenantId;
    private String name;
    private String type;
    private String routingKey;
    private Long maxDevices;
    private Long maxAssets;
    private boolean fullSyncRequired;
}
