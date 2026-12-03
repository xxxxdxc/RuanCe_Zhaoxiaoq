// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.discovery;

import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.gen.transport.TransportProtos.ServiceInfo;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface ScServiceInfoProvider {

    String getServiceId();

    String getServiceType();

    ServiceInfo getServiceInfo();

    boolean isMonolith();

    boolean isService(ServiceType serviceType);

    ServiceInfo generateNewServiceInfoWithCurrentSystemInfo();

    List<IntegrationType> getSupportedIntegrationTypes();

    Set<UUID> getAssignedTenantProfiles();

    boolean setReady(boolean ready);

}
