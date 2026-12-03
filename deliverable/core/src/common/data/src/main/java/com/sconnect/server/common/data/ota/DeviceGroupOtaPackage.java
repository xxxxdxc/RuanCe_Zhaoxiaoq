// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.ota;

import lombok.Data;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.OtaPackageId;

import java.util.UUID;

@Data
public class DeviceGroupOtaPackage {
    private UUID id;
    private EntityGroupId groupId;
    private OtaPackageType otaPackageType;
    private OtaPackageId otaPackageId;
    private long otaPackageUpdateTime;
}
