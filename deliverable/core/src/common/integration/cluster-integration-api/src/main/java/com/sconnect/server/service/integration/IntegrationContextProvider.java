// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.sconnect.integration.api.IntegrationContext;
import com.sconnect.server.common.data.integration.Integration;

public interface IntegrationContextProvider {

    IntegrationContext buildIntegrationContext(Integration configuration);

}
