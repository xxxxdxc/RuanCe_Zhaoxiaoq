// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.rule;

import org.springframework.data.jpa.repository.JpaRepository;
import com.sconnect.server.dao.model.sql.RuleChainDetailsEntity;

import java.util.UUID;

public interface RuleChainDetailsRepository extends JpaRepository<RuleChainDetailsEntity, UUID> {

}
