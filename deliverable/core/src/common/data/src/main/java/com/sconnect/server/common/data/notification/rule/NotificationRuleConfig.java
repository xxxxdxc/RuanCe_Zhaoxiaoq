// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification.rule;

import lombok.Data;
import com.sconnect.server.common.data.validation.NoXss;

import java.io.Serializable;

@Data
public class NotificationRuleConfig implements Serializable {

    @NoXss
    private String description;

}
