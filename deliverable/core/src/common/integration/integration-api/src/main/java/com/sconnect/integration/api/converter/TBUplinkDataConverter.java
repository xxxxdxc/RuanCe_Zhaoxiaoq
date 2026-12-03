// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.converter;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.integration.api.data.UplinkData;
import com.sconnect.integration.api.data.UplinkMetaData;

import java.util.List;
import java.util.concurrent.ExecutorService;

public interface TBUplinkDataConverter extends TBDataConverter {

    ListenableFuture<List<UplinkData>> convertUplink(ConverterContext context, byte[] data, UplinkMetaData metadata,
                                                     ExecutorService callBackExecutorService) throws Exception;

}
