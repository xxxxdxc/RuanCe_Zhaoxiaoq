// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.iot_hub;

import lombok.Data;
import com.sconnect.server.common.data.id.WidgetTypeId;

@Data
public class WidgetInstalledItemDescriptor implements IotHubInstalledItemDescriptor {

    private WidgetTypeId widgetTypeId;

}
