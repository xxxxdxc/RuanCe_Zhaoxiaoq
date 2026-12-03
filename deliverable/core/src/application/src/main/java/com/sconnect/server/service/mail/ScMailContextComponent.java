// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.mail;

import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.secret.SecretConfigurationService;
import com.sconnect.server.dao.settings.AdminSettingsService;

@Component
@Data
@Lazy
public class ScMailContextComponent {

    @Value("${actors.rule.allow_system_mail_service}")
    private boolean allowSystemMailService;

    @Autowired
    private AdminSettingsService adminSettingsService;

    @Autowired
    private AttributesService attributesService;

    @Autowired
    private SecretConfigurationService secretConfigurationService;

}
