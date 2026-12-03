// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions.data.definition;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.server.common.data.asset.AssetProfile;

@Data
@EqualsAndHashCode(callSuper = true)
public class AssetProfileDefinition extends AssetProfile {

    private String jsonId;

}
