// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.blob;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.blob.BlobEntityInfo;

public interface ScBlobService {

    void delete(BlobEntityInfo blobEntityInfo, User user);

}
