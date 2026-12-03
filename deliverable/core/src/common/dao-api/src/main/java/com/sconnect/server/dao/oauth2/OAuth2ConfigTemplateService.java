// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.oauth2;

import com.sconnect.server.common.data.id.OAuth2ClientRegistrationTemplateId;
import com.sconnect.server.common.data.oauth2.OAuth2ClientRegistrationTemplate;

import java.util.List;
import java.util.Optional;

public interface OAuth2ConfigTemplateService {
    OAuth2ClientRegistrationTemplate saveClientRegistrationTemplate(OAuth2ClientRegistrationTemplate clientRegistrationTemplate);

    Optional<OAuth2ClientRegistrationTemplate> findClientRegistrationTemplateByProviderId(String providerId);

    OAuth2ClientRegistrationTemplate findClientRegistrationTemplateById(OAuth2ClientRegistrationTemplateId templateId);

    List<OAuth2ClientRegistrationTemplate> findAllClientRegistrationTemplates();

    void deleteClientRegistrationTemplateById(OAuth2ClientRegistrationTemplateId templateId);
}
