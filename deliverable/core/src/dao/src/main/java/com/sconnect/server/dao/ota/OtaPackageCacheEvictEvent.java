// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.ota;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.server.common.data.id.OtaPackageId;

@Data
@RequiredArgsConstructor
class OtaPackageCacheEvictEvent {

    private final OtaPackageId id;

}
