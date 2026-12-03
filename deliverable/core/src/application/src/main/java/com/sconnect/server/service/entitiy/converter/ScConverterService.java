// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.converter;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.converter.Converter;

public interface ScConverterService {

    Converter save(Converter entity, User user) throws Exception;

    void delete(Converter entity, User user);
}
