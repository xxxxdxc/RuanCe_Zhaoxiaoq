// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.edge.EdgeSettings;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;

import java.util.List;

public interface DownlinkMessageService {

    ListenableFuture<List<Void>> processDownlinkMsg(TenantId tenantId,
                                                    CustomerId edgeCustomerId,
                                                    DownlinkMsg downlinkMsg,
                                                    EdgeSettings currentEdgeSettings);

}