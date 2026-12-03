// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.SchedulerEventFilter;
import com.sconnect.server.edgequery.data.EntityData;
import com.sconnect.server.edgequery.query.EdgeQueryQuery;
import com.sconnect.server.edgequery.repo.TenantRepo;

public class SchedulerEventQueryProcessor extends AbstractSimpleQueryProcessor<SchedulerEventFilter> {

    public SchedulerEventQueryProcessor(TenantRepo repo, QueryContext ctx, EdgeQueryQuery query) {
        super(repo, ctx, query, (SchedulerEventFilter) query.getEntityFilter(), EntityType.SCHEDULER_EVENT);
    }

    @Override
    protected boolean matches(EntityData<?> ed) {
        return super.matches(ed) && (filter.getEventType() == null || filter.getEventType().equals(ed.getFields().getType()))
                && (filter.getOriginator() == null || filter.getOriginator().equals(ed.getFields().getOriginatorId()));
    }

}
