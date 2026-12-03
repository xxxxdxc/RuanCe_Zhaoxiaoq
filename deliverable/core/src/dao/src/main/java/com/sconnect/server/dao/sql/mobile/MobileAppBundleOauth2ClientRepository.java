// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.mobile;

import org.springframework.data.jpa.repository.JpaRepository;
import com.sconnect.server.dao.model.sql.MobileAppOauth2ClientCompositeKey;
import com.sconnect.server.dao.model.sql.MobileAppBundleOauth2ClientEntity;

import java.util.List;
import java.util.UUID;

public interface MobileAppBundleOauth2ClientRepository extends JpaRepository<MobileAppBundleOauth2ClientEntity, MobileAppOauth2ClientCompositeKey> {

    List<MobileAppBundleOauth2ClientEntity> findAllByMobileAppBundleId(UUID mobileAppId);

}
