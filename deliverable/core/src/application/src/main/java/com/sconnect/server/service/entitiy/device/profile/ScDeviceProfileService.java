// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.device.profile;

import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.service.security.model.SecurityUser;

public interface ScDeviceProfileService {

    DeviceProfile save(DeviceProfile deviceProfile, SecurityUser user) throws Exception;

    void delete(DeviceProfile deviceProfile, User user) throws SconnectException;

    DeviceProfile setDefaultDeviceProfile(DeviceProfile deviceProfile, DeviceProfile previousDefaultDeviceProfile, User user) throws SconnectException;
}
