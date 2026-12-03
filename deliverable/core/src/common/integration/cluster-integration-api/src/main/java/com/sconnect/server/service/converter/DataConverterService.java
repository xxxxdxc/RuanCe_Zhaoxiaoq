// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.converter;

import com.sconnect.integration.api.converter.TBDataConverter;
import com.sconnect.integration.api.converter.TBDownlinkDataConverter;
import com.sconnect.integration.api.converter.TBUplinkDataConverter;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.TenantId;

import java.util.Optional;

/**
 * Created by ashvayka on 02.12.17.
 */
public interface DataConverterService {

    TBDataConverter createConverter(Converter converter);

    TBDataConverter updateConverter(Converter converter);

    void deleteConverter(ConverterId converterId);

    Optional<TBUplinkDataConverter> getUplinkConverterById(TenantId tenantId, ConverterId converterId);

    Optional<TBDownlinkDataConverter> getDownlinkConverterById(TenantId tenantId, ConverterId converterId);

}
