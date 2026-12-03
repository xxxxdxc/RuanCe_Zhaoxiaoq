// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.security.model.mfa.provider;

public enum TwoFaProviderType {
    TOTP,
    SMS,
    EMAIL,
    BACKUP_CODE
}
