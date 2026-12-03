// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.user;

import lombok.Data;
import com.sconnect.server.common.data.settings.UserSettingsCompositeKey;

@Data
public class UserSettingsEvictEvent {
    private final UserSettingsCompositeKey key;
}
