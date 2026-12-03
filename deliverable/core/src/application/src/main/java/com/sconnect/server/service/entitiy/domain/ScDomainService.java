// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.domain;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.domain.Domain;
import com.sconnect.server.common.data.id.OAuth2ClientId;

import java.util.List;

public interface ScDomainService {

    Domain save(Domain domain, List<OAuth2ClientId> oAuth2Clients, User user) throws Exception;

    void updateOauth2Clients(Domain domain, List<OAuth2ClientId> oAuth2ClientIds, User user);

    void delete(Domain domain, User user);

}
