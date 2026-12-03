// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.integration.api.converter.TBDownlinkDataConverter;
import com.sconnect.integration.api.converter.TBUplinkDataConverter;
import com.sconnect.server.common.data.integration.Integration;

@Data
@AllArgsConstructor
public class ScIntegrationInitParams {

    private final IntegrationContext context;

    private final Integration configuration;

    private final TBUplinkDataConverter uplinkConverter;

    private final TBDownlinkDataConverter downlinkConverter;
}
