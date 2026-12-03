// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.mobile;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.id.OAuth2ClientId;
import com.sconnect.server.common.data.mobile.bundle.MobileAppBundle;

import java.util.List;

public interface ScMobileAppBundleService {

    MobileAppBundle save(MobileAppBundle mobileAppBundle, List<OAuth2ClientId> oauth2Clients, User user) throws Exception;

    void updateOauth2Clients(MobileAppBundle mobileAppBundle, List<OAuth2ClientId> oAuth2ClientIds, User user);

    void delete(MobileAppBundle mobileAppBundle, User user);

}
