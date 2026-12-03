// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.edge;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.rule.RuleChain;
import com.sconnect.server.common.data.sync.ie.importing.csv.BulkImportColumnType;
import com.sconnect.server.dao.edge.EdgeService;
import com.sconnect.server.dao.rule.RuleChainService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.edge.ScEdgeService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.sync.ie.importing.csv.AbstractBulkImportService;

import java.util.Map;
import java.util.Optional;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class EdgeBulkImportService extends AbstractBulkImportService<Edge> {
    private final EdgeService edgeService;
    private final ScEdgeService scEdgeService;
    private final RuleChainService ruleChainService;

    @Override
    protected void setEntityFields(Edge entity, Map<BulkImportColumnType, String> fields) {
        ObjectNode additionalInfo = getOrCreateAdditionalInfoObj(entity);
        fields.forEach((columnType, value) -> {
            switch (columnType) {
                case NAME:
                    entity.setName(value);
                    break;
                case TYPE:
                    entity.setType(value);
                    break;
                case LABEL:
                    entity.setLabel(value);
                    break;
                case DESCRIPTION:
                    additionalInfo.set("description", new TextNode(value));
                    break;
                case CLOUD_ENDPOINT:
                    entity.setCloudEndpoint(value);
                    break;
                case ROUTING_KEY:
                    entity.setRoutingKey(value);
                    break;
                case SECRET:
                    entity.setSecret(value);
                    break;
            }
        });
        entity.setAdditionalInfo(additionalInfo);
    }

    @SneakyThrows
    @Override
    protected Edge saveEntity(SecurityUser user, Edge entity, EntityGroup entityGroup, Map<BulkImportColumnType, String> fields) {
        RuleChain edgeTemplateRootRuleChain = ruleChainService.getEdgeTemplateRootRuleChain(user.getTenantId());
        return scEdgeService.save(entity, edgeTemplateRootRuleChain, entityGroup, user);
    }

    @Override
    protected Edge findOrCreateEntity(TenantId tenantId, String name) {
        return Optional.ofNullable(edgeService.findEdgeByTenantIdAndName(tenantId, name))
                .orElseGet(Edge::new);
    }

    @Override
    protected void setOwners(Edge entity, TenantId tenantId, CustomerId customerId) {
        entity.setTenantId(tenantId);
        entity.setCustomerId(customerId);
    }

    @Override
    protected EntityType getEntityType() {
        return EntityType.EDGE;
    }

}
