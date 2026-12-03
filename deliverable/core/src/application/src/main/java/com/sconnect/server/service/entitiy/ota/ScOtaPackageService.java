// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.ota;

import com.sconnect.server.common.data.OtaPackageInfo;
import com.sconnect.server.common.data.SaveOtaPackageInfoRequest;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.ota.ChecksumAlgorithm;

public interface ScOtaPackageService {

    OtaPackageInfo save(SaveOtaPackageInfoRequest saveOtaPackageInfoRequest, User user) throws SconnectException;

    OtaPackageInfo saveOtaPackageData(OtaPackageInfo otaPackageInfo, String checksum, ChecksumAlgorithm checksumAlgorithm,
                                      byte[] data, String filename, String contentType, User user) throws SconnectException;

    void delete(OtaPackageInfo otaPackageInfo, User user) throws SconnectException;

}
