// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.custommenu;

import com.sconnect.server.common.data.CustomMenuDeleteResult;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.menu.CMAssigneeType;
import com.sconnect.server.common.data.menu.CustomMenu;
import com.sconnect.server.common.data.menu.CustomMenuInfo;
import com.sconnect.server.dao.menu.CustomMenuCacheKey;

import java.util.List;

public interface ScCustomMenuService extends EtagCacheService<CustomMenuCacheKey> {

    CustomMenu createCustomMenu(CustomMenuInfo customMenuInfo, List<EntityId> assignToList, boolean force) throws SconnectException;

    CustomMenu updateCustomMenu(CustomMenu customMenu, boolean force) throws SconnectException;

    void updateAssigneeList(CustomMenu oldCustomMenu, CMAssigneeType newAssigneeType, List<EntityId> newAssignToList, String[] userGroupNames, boolean force) throws SconnectException;

    CustomMenuDeleteResult deleteCustomMenu(CustomMenu customMenu, boolean force);
}
