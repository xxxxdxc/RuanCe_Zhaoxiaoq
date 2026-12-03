// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data;

import com.sconnect.server.common.data.id.OtaPackageId;

public interface HasOtaPackage {

    OtaPackageId getFirmwareId();

    OtaPackageId getSoftwareId();

    void setFirmwareId(OtaPackageId otaPackageId);

    void setSoftwareId(OtaPackageId otaPackageId);
}
