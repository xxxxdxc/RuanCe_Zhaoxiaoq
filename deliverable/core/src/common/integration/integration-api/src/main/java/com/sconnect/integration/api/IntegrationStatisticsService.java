// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api;

import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;

public interface IntegrationStatisticsService {

    void onIntegrationStateUpdate(IntegrationType integrationType, ComponentLifecycleEvent state, boolean success);

    void onIntegrationsCountUpdate(IntegrationType integrationType, int started, int failed);

    void onUplinkMsg(IntegrationType integrationType, boolean success);

    void onDownlinkMsg(IntegrationType integrationType, boolean success);

    void printStats();

    void reset();

}
