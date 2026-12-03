// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.auth;

import com.sconnect.server.common.data.DeviceProfile;

public interface DeviceProfileAware {

    DeviceProfile getDeviceProfile();

}
