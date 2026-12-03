// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.housekeeper.processor;

import org.springframework.stereotype.Component;
import org.thingsboard.ai.common.channel.ChannelProtocol;
import com.sconnect.server.common.data.housekeeper.HousekeeperTaskType;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.ScAiTokenProvider;
import com.sconnect.server.service.ai.transport.ScAiOperations;
import com.sconnect.server.service.security.system.SystemSecurityService;

import java.util.Optional;

@Component
@ScCoreComponent
public class AiTenantDataDeletionTaskProcessor extends AiDataDeletionTaskProcessor {

    public AiTenantDataDeletionTaskProcessor(Optional<ScAiTokenProvider> tokenProvider, ScAiOperations operations,
                                             SystemSecurityService systemSecurityService) {
        super(tokenProvider, operations, systemSecurityService);
    }

    @Override
    protected String operationType() {
        return ChannelProtocol.TENANT_DATA_DELETE;
    }

    @Override
    public HousekeeperTaskType getTaskType() {
        return HousekeeperTaskType.DELETE_AI_TENANT_DATA;
    }

}
