// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.edge;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.rule.RuleChain;

import java.util.List;

public interface ScEdgeService {

    Edge save(Edge edge, RuleChain edgeTemplateRootRuleChain, EntityGroup entityGroup, User user) throws Exception;

    void delete(EdgeId edgeId, User user);

    void delete(Edge edge, User user);

    Edge save(Edge edge, RuleChain edgeTemplateRootRuleChain, List<EntityGroup> entityGroups, User user) throws Exception;

    Edge setEdgeRootRuleChain(Edge edge, RuleChainId ruleChainId, User user) throws Exception;

}
