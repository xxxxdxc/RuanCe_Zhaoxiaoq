// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.widgets.bundle;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.id.WidgetTypeId;
import com.sconnect.server.common.data.id.WidgetsBundleId;
import com.sconnect.server.common.data.widget.WidgetsBundle;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;

public interface ScWidgetsBundleService {

    WidgetsBundle save(WidgetsBundle entity, SecurityUser currentUser) throws Exception;

    void delete(WidgetsBundle entity, User user);

    void updateWidgetsBundleWidgetTypes(WidgetsBundleId widgetsBundleId, List<WidgetTypeId> widgetTypeIds, User user) throws Exception;

    void updateWidgetsBundleWidgetFqns(WidgetsBundleId widgetsBundleId, List<String> widgetFqns, User user) throws Exception;


}
