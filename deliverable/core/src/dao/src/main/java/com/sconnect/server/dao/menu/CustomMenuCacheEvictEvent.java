// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.menu;

import com.sconnect.server.common.data.id.CustomMenuId;
import com.sconnect.server.common.data.id.TenantId;

public record CustomMenuCacheEvictEvent (TenantId tenantId, CustomMenuId customMenuId) {}
