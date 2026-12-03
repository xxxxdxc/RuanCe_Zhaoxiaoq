// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.mobile;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.mobile.app.MobileApp;

public interface ScMobileAppService {

    MobileApp save(MobileApp mobileApp, User user) throws Exception;

    void delete(MobileApp mobileApp, User user);

}
