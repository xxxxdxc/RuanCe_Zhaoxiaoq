// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.action;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmApiCallResult;
import com.sconnect.server.common.data.id.AlarmId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.msg.ScMsg;

import static com.google.common.util.concurrent.Futures.immediateFuture;
import static com.google.common.util.concurrent.Futures.transform;
import static com.google.common.util.concurrent.Futures.transformAsync;

@RuleNode(
        type = ComponentType.ACTION,
        name = "clear alarm", relationTypes = {"Cleared", "False"},
        configClazz = ScClearAlarmNodeConfiguration.class,
        nodeDescription = "Clear Alarm",
        nodeDetails = """
                Details - JS function that creates JSON object based on incoming message. This object will be added into Alarm.details field.
                Node output:
                If alarm was not cleared, original message is returned. Otherwise new Message returned with type 'ALARM', Alarm object in 'msg' property and 'metadata' will contains 'isClearedAlarm' property.
                Message payload can be accessed via <code>msg</code> property. For example <code>'temperature = ' + msg.temperature ;</code>.
                Message metadata can be accessed via <code>metadata</code> property. For example <code>'name = ' + metadata.customerName;</code>.""",
        configDirective = "scActionNodeClearAlarmConfig",
        icon = "notifications_off",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/clear-alarm/"
)
public class ScClearAlarmNode extends ScAbstractAlarmNode<ScClearAlarmNodeConfiguration> {

    @Override
    protected ScClearAlarmNodeConfiguration loadAlarmNodeConfig(ScNodeConfiguration configuration) throws ScNodeException {
        return ScNodeUtils.convert(configuration, ScClearAlarmNodeConfiguration.class);
    }

    @Override
    protected ListenableFuture<ScAlarmResult> processAlarm(ScContext ctx, ScMsg msg) {
        String alarmType = ScNodeUtils.processPattern(config.getAlarmType(), msg);

        ListenableFuture<Alarm> alarmFuture;
        if (msg.getOriginator().getEntityType() == EntityType.ALARM) {
            alarmFuture = ctx.getAlarmService().findAlarmByIdAsync(ctx.getTenantId(), new AlarmId(msg.getOriginator().getId()));
        } else {
            alarmFuture = ctx.getAlarmService().findLatestActiveByOriginatorAndTypeAsync(ctx.getTenantId(), msg.getOriginator(), alarmType);
        }

        return transformAsync(alarmFuture, alarm -> {
            if (alarm != null && !alarm.getStatus().isCleared()) {
                return clearAlarmAsync(ctx, msg, alarm);
            }
            return immediateFuture(new ScAlarmResult(false, false, false, null));
        }, ctx.getDbCallbackExecutor());
    }

    private ListenableFuture<ScAlarmResult> clearAlarmAsync(ScContext ctx, ScMsg msg, Alarm alarm) {
        ListenableFuture<JsonNode> asyncDetails = buildAlarmDetails(msg, alarm.getDetails());
        return transform(asyncDetails, details -> {
            AlarmApiCallResult result = ctx.getAlarmService().clearAlarm(ctx.getTenantId(), alarm.getOriginator(), alarm.getId(), System.currentTimeMillis(), details);
            if (result.isSuccessful()) {
                return new ScAlarmResult(false, false, result.isCleared(), result.getAlarm());
            } else {
                return new ScAlarmResult(false, false, false, alarm);
            }
        }, ctx.getDbCallbackExecutor());
    }

}
