// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.scheduler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.SchedulerEventId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.scheduler.SchedulerEvent;
import com.sconnect.server.common.data.scheduler.SchedulerEventInfo;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.gen.edge.v1.SchedulerEventUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
public abstract class BaseSchedulerEventProcessor extends BaseEdgeProcessor {

    @Autowired
    private DataValidator<SchedulerEvent> schedulerEventValidator;

    protected Boolean saveOrUpdateSchedulerEvent(TenantId tenantId, SchedulerEventId schedulerEventId, SchedulerEventUpdateMsg schedulerEventUpdateMsg) {
        boolean created = false;
        try {
            SchedulerEvent schedulerEvent = JacksonUtil.fromString(schedulerEventUpdateMsg.getEntity(), SchedulerEvent.class, true);
            if (schedulerEvent == null) {
                throw new RuntimeException("[{" + tenantId + "}] schedulerEventUpdateMsg {" + schedulerEventUpdateMsg + "} cannot be converted to scheduler event");
            }
            SchedulerEvent existingSchedulerEvent = edgeCtx.getSchedulerEventService().findSchedulerEventById(tenantId, schedulerEventId);
            if (existingSchedulerEvent == null) {
                created = true;
                schedulerEvent.setId(null);
            }
            schedulerEventValidator.validate(schedulerEvent, SchedulerEventInfo::getTenantId);
            if (created) {
                updateEnabledBasedOnCreationRules(schedulerEvent);
                schedulerEvent.setId(schedulerEventId);
            } else {
                schedulerEvent.setEnabled(existingSchedulerEvent.isEnabled());
            }
            edgeCtx.getSchedulerEventService().saveSchedulerEvent(schedulerEvent, false);

        } catch (Exception e) {
            log.error("[{}] Failed to process scheduler event update msg [{}]", tenantId, schedulerEventUpdateMsg, e);
            throw e;
        }
        return created;
    }

    private void updateEnabledBasedOnCreationRules(SchedulerEvent newSchedulerEvent) {
        boolean isEnabled = newSchedulerEvent.isEnabled() && isEnabledDuringCreation();
        newSchedulerEvent.setEnabled(isEnabled);
    }

    protected abstract boolean isEnabledDuringCreation();

    protected abstract void setCustomerId(TenantId tenantId, CustomerId customerId, SchedulerEvent schedulerEvent);
}
