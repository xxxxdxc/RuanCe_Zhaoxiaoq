// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.widgets.type;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.widget.WidgetTypeDetails;
import com.sconnect.server.service.security.model.SecurityUser;

public interface ScWidgetTypeService {

    WidgetTypeDetails save(WidgetTypeDetails widgetTypeDetails, boolean updateExistingByFqn, SecurityUser user) throws Exception;

    void delete(WidgetTypeDetails widgetTypeDetails, User user);

}
