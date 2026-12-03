// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.install.update;

import com.sconnect.server.common.data.BaseDataWithAdditionalInfo;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.UUIDBased;

public abstract class GroupAllPaginatedUpdater<I, D extends BaseDataWithAdditionalInfo<? extends UUIDBased>> extends PaginatedUpdater<I,D> {

    protected final EntityGroup groupAll;

    public GroupAllPaginatedUpdater(EntityGroup groupAll) {
        this.groupAll = groupAll;
    }

    @Override
    protected void updateEntity(D entity) {
        updateGroupEntity(entity, groupAll);
    }

    protected abstract void updateGroupEntity(D entity, EntityGroup groupAll);

}
