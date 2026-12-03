// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.converter.wrapper;

import com.sconnect.integration.api.data.UplinkMetaData;
import com.sconnect.server.common.data.util.ScPair;

import java.util.Set;

public interface ConverterUnwrapper {

    ScPair<byte[], UplinkMetaData<Object>> unwrap(byte[] payload, UplinkMetaData metadata) throws Exception;

    Set<String> getKeys();

}
