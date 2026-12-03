// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.widget;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.id.WidgetTypeId;
import com.sconnect.server.common.data.id.WidgetsBundleId;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WidgetsBundleWidget {

    private WidgetsBundleId widgetsBundleId;
    private WidgetTypeId widgetTypeId;
    private int widgetTypeOrder;

}
