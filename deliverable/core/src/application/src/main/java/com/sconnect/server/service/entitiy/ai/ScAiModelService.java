// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.ai;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.ai.AiModel;

public interface ScAiModelService {

    AiModel save(AiModel model, User user);

    boolean delete(AiModel model, User user);

}
