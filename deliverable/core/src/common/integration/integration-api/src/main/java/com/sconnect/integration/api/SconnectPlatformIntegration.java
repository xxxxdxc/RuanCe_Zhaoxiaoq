// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.integration.Integration;

public interface SconnectPlatformIntegration<T> {

    Integration getConfiguration();

    void validateConfiguration(Integration configuration, boolean allowLocalNetworkHosts) throws SconnectException;

    void checkConnection(Integration integration, IntegrationContext ctx) throws SconnectException;

    void init(ScIntegrationInitParams params) throws Exception;

    void update(ScIntegrationInitParams params) throws Exception;

    void destroy();

    void process(T msg);

    ListenableFuture<Void> processAsync(T msg);

    void onDownlinkMsg(IntegrationDownlinkMsg msg);

    IntegrationStatistics popStatistics();

}
