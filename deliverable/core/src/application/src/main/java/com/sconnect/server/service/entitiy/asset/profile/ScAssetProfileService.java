// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.asset.profile;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.asset.AssetProfile;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.service.security.model.SecurityUser;

public interface ScAssetProfileService {

    AssetProfile save(AssetProfile assetProfile, SecurityUser user) throws Exception;

    void delete(AssetProfile assetProfile, User user) throws SconnectException;

    AssetProfile setDefaultAssetProfile(AssetProfile assetProfile, AssetProfile previousDefaultAssetProfile, User user) throws SconnectException;

}
