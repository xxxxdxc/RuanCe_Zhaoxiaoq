// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.security.model.mfa.account;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.sconnect.server.common.data.security.model.mfa.provider.TwoFaProviderType;

import java.util.LinkedHashMap;

@Data
@Schema(description = "Account Two-Factor Authentication Settings")
public class AccountTwoFaSettings {
    private LinkedHashMap<TwoFaProviderType, TwoFaAccountConfig> configs;
}
