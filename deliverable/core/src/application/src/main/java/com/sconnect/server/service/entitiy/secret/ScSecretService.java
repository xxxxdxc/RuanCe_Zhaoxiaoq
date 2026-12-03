// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.secret;

import com.sconnect.server.common.data.ScSecretDeleteResult;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.common.data.secret.SecretInfo;

public interface ScSecretService {

    SecretInfo save(Secret secret, User user) throws SconnectException;

    ScSecretDeleteResult delete(SecretInfo secretInfo, User user);

}
