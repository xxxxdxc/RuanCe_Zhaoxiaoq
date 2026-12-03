// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.report.configuration;

import lombok.Data;
import com.sconnect.server.common.data.report.configuration.style.Font;
import com.sconnect.server.common.data.report.configuration.style.TextAlignment;
import com.sconnect.server.common.data.report.configuration.style.VerticalAlignment;

@Data
public class CellSettings {

    private Font font;
    private String color;
    private String backgroundColor;
    private TextAlignment textAlignment;
    private VerticalAlignment verticalAlignment;

}
