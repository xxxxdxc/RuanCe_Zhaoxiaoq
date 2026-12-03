// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.sync.versioncontrol.request.load;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@Schema
@EqualsAndHashCode(callSuper = true)
public class EntityTypeVersionLoadConfig extends VersionLoadConfig {

    private boolean removeOtherEntities;
    private boolean findExistingEntityByName;

}
