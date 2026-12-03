// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.compose;

import com.google.common.util.concurrent.FutureCallback;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.rule.engine.api.AttributesSaveRequest;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.agent.AgentAppUnit;
import com.sconnect.server.common.data.agent.AgentAppUnitType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.StringDataEntry;
import com.sconnect.server.gen.agent.v1.ContainerInfo;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.Map;

@Service
@ScCoreComponent
@Slf4j
@RequiredArgsConstructor
public class ComposeUnitStateWriter {

    private static final String STATE_ATTR_KEY = "state";

    private final TelemetrySubscriptionService tsSubService;

    public void writeStates(TenantId tenantId, Map<AgentAppUnitKey, AgentAppUnit> units, Map<String, ContainerInfo> containerStates) {
        for (var entry : containerStates.entrySet()) {
            AgentAppUnit unit = units.get(new AgentAppUnitKey(AgentAppUnitType.CONTAINER, entry.getKey()));
            if (unit == null) {
                continue;
            }
            String state = entry.getValue().getState();
            tsSubService.saveAttributes(AttributesSaveRequest.builder()
                    .tenantId(tenantId)
                    .entityId(unit.getId())
                    .scope(AttributeScope.SERVER_SCOPE)
                    .entry(new StringDataEntry(STATE_ATTR_KEY, state))
                    .callback(getSaveCallback(tenantId, unit, state))
                    .build());
        }
    }

    private FutureCallback<Void> getSaveCallback(TenantId tenantId, AgentAppUnit unit, String state) {
        return new FutureCallback<>() {
            @Override
            public void onSuccess(Void result) {
                log.trace("[{}] Updated {} [{}] for unit [{}]", tenantId, STATE_ATTR_KEY, state, unit.getIdentifier());
            }

            @Override
            public void onFailure(Throwable t) {
                log.warn("[{}] Failed to update {} [{}] for unit [{}]", tenantId, STATE_ATTR_KEY, state, unit.getIdentifier(), t);
            }
        };
    }
}
