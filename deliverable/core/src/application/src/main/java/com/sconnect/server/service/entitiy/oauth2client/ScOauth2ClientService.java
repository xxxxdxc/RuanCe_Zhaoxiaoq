// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.oauth2client;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.oauth2.OAuth2Client;

public interface ScOauth2ClientService {

    OAuth2Client save(OAuth2Client oAuth2Client, User user) throws Exception;

    void delete(OAuth2Client oAuth2Client, User user);

}
