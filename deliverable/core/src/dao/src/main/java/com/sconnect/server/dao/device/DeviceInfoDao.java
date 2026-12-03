// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.device;

import com.sconnect.server.common.data.DeviceInfo;
import com.sconnect.server.common.data.DeviceInfoFilter;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

public interface DeviceInfoDao extends Dao<DeviceInfo> {

    PageData<DeviceInfo> findDeviceInfosByFilter(DeviceInfoFilter filter, PageLink pageLink);

}
