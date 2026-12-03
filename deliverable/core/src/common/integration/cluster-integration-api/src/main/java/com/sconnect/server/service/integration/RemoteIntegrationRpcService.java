// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.integration.Integration;

public interface RemoteIntegrationRpcService {

    void updateIntegration(Integration integration);

    void updateConverter(Converter converter);

    boolean handleRemoteDownlink(IntegrationDownlinkMsg msg);
}
