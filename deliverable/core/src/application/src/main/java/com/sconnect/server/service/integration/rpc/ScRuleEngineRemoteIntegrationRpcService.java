// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration.rpc;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.service.integration.RemoteIntegrationRpcService;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@RequiredArgsConstructor
@Service
@Slf4j
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.RULE_ENGINE + "' && '${integrations.rpc.enabled:false}'=='true'")
public class ScRuleEngineRemoteIntegrationRpcService implements RemoteIntegrationRpcService {

    private final ScServiceInfoProvider serviceInfoProvider;
    private final RemoteIntegrationSessionService sessionsCache;
    private final ScClusterService clusterService;

    @Override
    public void updateIntegration(Integration configuration) {
    }

    @Override
    public void updateConverter(Converter converter) {
    }

    @Override
    public boolean handleRemoteDownlink(IntegrationDownlinkMsg msg) {
        IntegrationSession remoteSession = sessionsCache.findIntegrationSession(msg.getIntegrationId());
        if (remoteSession != null && !remoteSession.getServiceId().equals(serviceInfoProvider.getServiceId())) {
            log.debug("[{}] Remote integration session found for [{}] downlink @ Server [{}].", msg.getIntegrationId(), msg.getEntityId(), remoteSession.getServiceId());
            clusterService.pushNotificationToCore(remoteSession.getServiceId(), msg, null);
            return true;
        }
        return false;
    }

}
