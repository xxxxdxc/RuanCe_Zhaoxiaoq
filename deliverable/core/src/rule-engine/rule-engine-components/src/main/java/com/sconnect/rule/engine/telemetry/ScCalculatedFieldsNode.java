// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.telemetry;

import com.google.gson.JsonParser;
import com.sconnect.rule.engine.api.AttributesSaveRequest;
import com.sconnect.rule.engine.api.EmptyNodeConfiguration;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.TimeseriesSaveRequest;
import com.sconnect.server.common.adaptor.JsonConverter;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.sconnect.server.common.data.DataConstants.SCOPE;

@RuleNode(
        type = ComponentType.ACTION,
        name = "calculated fields and alarm rules",
        configClazz = EmptyNodeConfiguration.class,
        nodeDescription = "Pushes incoming messages to calculated fields and alarm rules services",
        nodeDetails = "Node enables the processing of calculated fields and alarm rules without persisting incoming messages to the database. " +
                "By default, the processing of calculated fields and alarm rules is triggered by the <b>save attributes</b> and <b>save time series</b> nodes. " +
                "This rule node accepts the same messages as these nodes but allows you to trigger the processing of calculated " +
                "fields or alarm rules independently, ensuring that derived data can be computed and utilized in real time without storing the original message in the database.",
        configDirective = "scNodeEmptyConfig",
        icon = "published_with_changes",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/calculated-fields/"
)
public class ScCalculatedFieldsNode implements ScNode {

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) {}

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        switch (msg.getInternalType()) {
            case POST_TELEMETRY_REQUEST -> processPostTelemetryRequest(ctx, msg);
            case POST_ATTRIBUTES_REQUEST -> processPostAttributesRequest(ctx, msg);
            default -> ctx.tellFailure(msg, new IllegalArgumentException("Unsupported msg type: " + msg.getType()));
        }
    }

    private void processPostTelemetryRequest(ScContext ctx, ScMsg msg) {
        Map<Long, List<KvEntry>> tsKvMap = JsonConverter.convertToTelemetry(JsonParser.parseString(msg.getData()), System.currentTimeMillis());

        if (tsKvMap.isEmpty()) {
            ctx.tellSuccess(msg);
            return;
        }

        List<TsKvEntry> tsKvEntryList = new ArrayList<>();
        for (Map.Entry<Long, List<KvEntry>> tsKvEntry : tsKvMap.entrySet()) {
            for (KvEntry kvEntry : tsKvEntry.getValue()) {
                tsKvEntryList.add(new BasicTsKvEntry(tsKvEntry.getKey(), kvEntry));
            }
        }

        TimeseriesSaveRequest timeseriesSaveRequest = TimeseriesSaveRequest.builder()
                .tenantId(ctx.getTenantId())
                .customerId(msg.getCustomerId())
                .entityId(msg.getOriginator())
                .entries(tsKvEntryList)
                .strategy(TimeseriesSaveRequest.Strategy.CF_ONLY)
                .previousCalculatedFieldIds(msg.getPreviousCalculatedFieldIds())
                .scMsgId(msg.getId())
                .scMsgType(msg.getInternalType())
                .callback(new TelemetryNodeCallback(ctx, msg))
                .build();

        ctx.getTelemetryService().saveTimeseries(timeseriesSaveRequest);
    }

    private void processPostAttributesRequest(ScContext ctx, ScMsg msg) {
        List<AttributeKvEntry> newAttributes = JsonConverter.convertToAttributes(JsonParser.parseString(msg.getData()));
        if (newAttributes.isEmpty()) {
            ctx.tellSuccess(msg);
            return;
        }
        AttributeScope scope = resolveScope(ctx, msg);
        if (scope == null) {
            return;
        }

        AttributesSaveRequest attributesSaveRequest = AttributesSaveRequest.builder()
                .tenantId(ctx.getTenantId())
                .entityId(msg.getOriginator())
                .scope(scope)
                .entries(newAttributes)
                .strategy(AttributesSaveRequest.Strategy.CF_ONLY)
                .previousCalculatedFieldIds(msg.getPreviousCalculatedFieldIds())
                .scMsgId(msg.getId())
                .scMsgType(msg.getInternalType())
                .callback(new TelemetryNodeCallback(ctx, msg))
                .build();
        ctx.getTelemetryService().saveAttributes(attributesSaveRequest);
    }

    private AttributeScope resolveScope(ScContext ctx, ScMsg msg) {
        String scopeStr = msg.getMetaData().getValue(SCOPE);

        if (StringUtils.isEmpty(scopeStr)) {
            ctx.tellFailure(msg, new IllegalArgumentException("Attribute scope is missing"));
            return null;
        }

        try {
            return AttributeScope.valueOf(scopeStr);
        } catch (IllegalArgumentException e) {
            ctx.tellFailure(msg, new IllegalArgumentException("Invalid attribute scope: " + scopeStr));
            return null;
        }
    }

}
