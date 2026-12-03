// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.user;

import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.security.UserAuthSettings;
import com.sconnect.server.dao.Dao;

public interface UserAuthSettingsDao extends Dao<UserAuthSettings> {

    UserAuthSettings findByUserId(UserId userId);

    void removeByUserId(UserId userId);

}
