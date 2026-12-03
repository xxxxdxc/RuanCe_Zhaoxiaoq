// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.converter;

import com.sconnect.server.common.data.converter.Converter;

public interface TBDataConverter {

    void init(Converter configuration);

    void update(Converter configuration);

    void destroy();

    String getName();

}
