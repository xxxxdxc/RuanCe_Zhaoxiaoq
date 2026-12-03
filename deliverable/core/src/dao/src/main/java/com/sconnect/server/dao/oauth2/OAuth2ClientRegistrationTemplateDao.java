// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.oauth2;

import com.sconnect.server.common.data.oauth2.OAuth2ClientRegistrationTemplate;
import com.sconnect.server.dao.Dao;

import java.util.List;
import java.util.Optional;

public interface OAuth2ClientRegistrationTemplateDao extends Dao<OAuth2ClientRegistrationTemplate> {

    Optional<OAuth2ClientRegistrationTemplate> findByProviderId(String providerId);

    List<OAuth2ClientRegistrationTemplate> findAll();
}
