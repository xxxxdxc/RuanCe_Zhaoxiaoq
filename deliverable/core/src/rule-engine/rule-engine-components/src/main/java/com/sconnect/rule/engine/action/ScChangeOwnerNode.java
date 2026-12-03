// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.action;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.util.Pair;
import com.sconnect.rule.engine.api.RuleNode;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.plugin.ComponentType;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.exception.DataValidationException;

import java.util.EnumSet;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.sconnect.common.util.DonAsynchron.withCallback;

@Slf4j
@RuleNode(
        type = ComponentType.ACTION,
        name = "change owner",
        configClazz = ScChangeOwnerNodeConfiguration.class,
        version = 1,
        nodeDescription = "Changes owner of the originator entity to the selected owner by type Tenant or Customer.",
        nodeDetails = "If <b>Tenant</b> is selected, rule node changes the owner of the originator to the tenant.<br>" +
                "If <b>Customer</b> is selected, rule node finds target owner by owner name pattern and then change the owner of the originator entity.</br>" +
                "If the target owner does not exist and the 'Create new owner if not exists' toggle is enabled, the rule node will create a new owner.<br>" +
                "If both 'Create new owner if not exists' and 'Create new owner as sub-customer of current owner' are enabled, the rule node creates a new owner as a sub-customer of the current owner.<br><br>" +
                "Output connections: <code>Success</code> - if an entity already belongs to this owner or entity owner is successfully changed, otherwise - <code>Failure</code>.",
        configDirective = "scActionNodeChangeOwnerConfig",
        icon = "assignment_ind",
        docUrl = "https://sconnect.io/docs/user-guide/rule-engine-2-0/nodes/action/change-owner/"
)
public class ScChangeOwnerNode implements ScNode {

    private static final Set<EntityType> supportedEntityTypes = EnumSet.of(EntityType.TENANT, EntityType.CUSTOMER);
    private static final String supportedEntityTypesStr = supportedEntityTypes.stream().map(Enum::name).collect(Collectors.joining(", "));

    private ScChangeOwnerNodeConfiguration config;
    private EntityType ownerType;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        config = ScNodeUtils.convert(configuration, ScChangeOwnerNodeConfiguration.class);
        ownerType = config.getOwnerType();
        if (ownerType == null) {
            throw new ScNodeException("Owner type should be specified!", true);
        }
        if (!supportedEntityTypes.contains(ownerType)) {
            throw new ScNodeException("Unsupported owner type '" + ownerType +
                    "'! Only " + supportedEntityTypesStr + " types are allowed.", true);
        }
        if (EntityType.TENANT.equals(ownerType)) {
            return;
        }
        if (StringUtils.isBlank(config.getOwnerNamePattern())) {
            throw new ScNodeException("Owner name should be specified!", true);
        }
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) throws ExecutionException, InterruptedException, ScNodeException {
        EntityId originator = msg.getOriginator();
        ListenableFuture<Void> changeOwnerFuture;
        switch (ownerType) {
            case TENANT -> changeOwnerFuture = changeOwnerAsync(ctx, originator, ctx.getTenantId(), false);
            case CUSTOMER -> {
                String ownerName = ScNodeUtils.processPattern(config.getOwnerNamePattern(), msg);
                ListenableFuture<Pair<CustomerId, Boolean>> customerIdFuture = findOrCreateCustomerAsync(ctx, msg, ownerName);
                changeOwnerFuture = Futures.transformAsync(customerIdFuture, customerId ->
                        changeOwnerAsync(ctx, originator, customerId.getFirst(), customerId.getSecond()), MoreExecutors.directExecutor());
            }
            default -> throw new UnsupportedOperationException("Unsupported owner type '" + ownerType +
                    "'! Only " + supportedEntityTypesStr + " types are allowed.");
        }
        withCallback(changeOwnerFuture, __ -> ctx.tellSuccess(msg), t -> ctx.tellFailure(msg, t), MoreExecutors.directExecutor());
    }

    private ListenableFuture<Pair<CustomerId, Boolean>> findOrCreateCustomerAsync(ScContext ctx, ScMsg msg, String ownerName) {
        CustomerService customerService = ctx.getCustomerService();
        TenantId tenantId = ctx.getTenantId();
        ListenableFuture<Optional<Customer>> optionalCustomerListenableFuture = customerService.findCustomerByTenantIdAndTitleAsync(tenantId, ownerName);
        return Futures.transform(optionalCustomerListenableFuture, customerOpt -> {
            if (customerOpt.isPresent()) {
                return Pair.of(customerOpt.get().getId(), false);
            }
            if (config.isCreateOwnerIfNotExists()) {
                try {
                    Customer newCustomer = new Customer();
                    newCustomer.setTitle(ownerName);
                    newCustomer.setTenantId(tenantId);
                    if (config.isCreateOwnerOnOriginatorLevel()) {
                        EntityId currentOriginatorOwnerId = ctx.getPeContext()
                                .getOwner(tenantId, msg.getOriginator());
                        newCustomer.setOwnerId(currentOriginatorOwnerId);
                    }
                    Customer savedCustomer = customerService.saveCustomer(newCustomer);
                    ctx.enqueue(ctx.customerCreatedMsg(savedCustomer, ctx.getSelfId()),
                            () -> log.trace("Pushed Customer Created message: {}", savedCustomer),
                            throwable -> log.warn("Failed to push Customer Created message: {}", savedCustomer, throwable));
                    return Pair.of(savedCustomer.getId(), true);
                } catch (DataValidationException e) {
                    return customerService.findCustomerByTenantIdAndTitle(tenantId, ownerName)
                            .map(customer -> Pair.of(customer.getId(), false))
                            .orElseThrow(() -> new RuntimeException("Failed to create customer with title '" + ownerName + "'", e));
                }
            }
            throw new NoSuchElementException("Customer with title '" + ownerName + "' doesn't exist!");
        }, MoreExecutors.directExecutor());
    }

    private ListenableFuture<Void> changeOwnerAsync(ScContext ctx, EntityId originator, EntityId targetOwnerId, boolean newOwnerCreated) {
        TenantId tenantId = ctx.getTenantId();
        return ctx.getDbCallbackExecutor().executeAsync(() -> {
            if (newOwnerCreated || !ctx.getPeContext().getOwner(tenantId, originator).equals(targetOwnerId)) {
                ctx.getPeContext().changeEntityOwner(tenantId, targetOwnerId, originator);
            }
            return null;
        });
    }

    @Override
    public ScPair<Boolean, JsonNode> upgrade(int fromVersion, JsonNode oldConfiguration) throws ScNodeException {
        boolean hasChanges = false;
        switch (fromVersion) {
            case 0:
                if (!oldConfiguration.has("createOwnerOnOriginatorLevel")) {
                    hasChanges = true;
                    ((ObjectNode) oldConfiguration).put("createOwnerOnOriginatorLevel", false)
                            .remove("ownerCacheExpiration");
                }
                break;
            default:
                break;
        }
        return new ScPair<>(hasChanges, oldConfiguration);
    }

}
