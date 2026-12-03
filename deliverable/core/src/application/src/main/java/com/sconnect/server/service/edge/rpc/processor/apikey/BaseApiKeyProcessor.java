// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.processor.apikey;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.id.ApiKeyId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.common.data.pat.ApiKey;
import com.sconnect.server.gen.edge.v1.ApiKeyUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
public abstract class BaseApiKeyProcessor extends BaseEdgeProcessor {

    protected boolean saveOrUpdateApiKey(TenantId tenantId, ApiKeyId apiKeyId, ApiKeyUpdateMsg apiKeyUpdateMsg) {
        boolean isCreated = false;
        try {
            ApiKey apiKey = JacksonUtil.fromString(apiKeyUpdateMsg.getEntity(), ApiKey.class, true);
            if (apiKey == null) {
                throw new RuntimeException("[{" + tenantId + "}] apiKeyUpdateMsg {" + apiKeyUpdateMsg + " } cannot be converted to apiKey");
            }

            ApiKey existingApiKey = edgeCtx.getApiKeyService().findApiKeyById(tenantId, apiKeyId);
            if (existingApiKey == null) {
                apiKey.setCreatedTime(Uuids.unixTimestamp(apiKeyId.getId()));
                isCreated = true;
            }

            apiKey.setId(apiKeyId);
            edgeCtx.getApiKeyService().saveApiKey(tenantId, apiKey, apiKey.getValue(), false);
        } catch (Exception e) {
            log.error("[{}] Failed to process apiKey update msg [{}]", tenantId, apiKeyUpdateMsg, e);
            throw e;
        }
        return isCreated;
    }

    protected void deleteApiKey(TenantId tenantId, Edge edge, ApiKeyId apiKeyId) {
        ApiKey apiKey = edgeCtx.getApiKeyService().findApiKeyById(tenantId, apiKeyId);
        if (apiKey != null) {
            edgeCtx.getApiKeyService().deleteApiKey(tenantId, apiKey, false);
            pushEntityEventToRuleEngine(tenantId, edge, apiKey, ScMsgType.ENTITY_DELETED);
        }
    }

}
