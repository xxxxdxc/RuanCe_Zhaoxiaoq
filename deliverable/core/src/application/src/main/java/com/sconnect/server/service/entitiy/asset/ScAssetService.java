// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.asset;

import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.NameConflictStrategy;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.AssetId;

import java.util.List;

public interface ScAssetService {

    Asset save(Asset asset, EntityGroup entityGroup) throws Exception;

    Asset save(Asset asset, EntityGroup entityGroup, User user) throws Exception;

    Asset save(Asset asset, List<EntityGroup> entityGroups, User user) throws Exception;

    Asset save(Asset asset, List<EntityGroup> entityGroups, NameConflictStrategy nameConflictStrategy, User user) throws Exception;

    void delete(Asset asset, User user);

    void delete(AssetId assetId, User user);
}
