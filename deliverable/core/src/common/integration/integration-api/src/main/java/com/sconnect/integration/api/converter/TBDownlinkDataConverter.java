// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.converter;

import com.sconnect.integration.api.data.DownlinkData;
import com.sconnect.integration.api.data.IntegrationMetaData;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;

public interface TBDownlinkDataConverter extends TBDataConverter {

    List<DownlinkData> convertDownLink(ConverterContext context, List<ScMsg> downLinkMsgs, IntegrationMetaData metadata) throws Exception;

}
