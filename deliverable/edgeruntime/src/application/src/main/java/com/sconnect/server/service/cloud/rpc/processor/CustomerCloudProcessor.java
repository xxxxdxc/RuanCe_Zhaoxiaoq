// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.gen.edge.v1.CustomerUpdateMsg;
import com.sconnect.server.gen.edge.v1.EdgeConfiguration;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class CustomerCloudProcessor extends BaseEdgeProcessor {

    public ListenableFuture<Void> processCustomerMsgFromCloud(TenantId tenantId, CustomerUpdateMsg customerUpdateMsg) throws SconnectException {
        CustomerId customerId = new CustomerId(new UUID(customerUpdateMsg.getIdMSB(), customerUpdateMsg.getIdLSB()));
        try {
            cloudSynchronizationManager.getSync().set(true);

            switch (customerUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE:
                case ENTITY_UPDATED_RPC_MESSAGE:
                    customerCreationLock.lock();
                    try {
                        Customer customer = JacksonUtil.fromString(customerUpdateMsg.getEntity(), Customer.class);
                        if (customer == null) {
                            throw new RuntimeException("[{" + tenantId + "}] customerUpdateMsg {" + customerUpdateMsg + "} cannot be converted to customer");
                        }
                        EntityId ownerId = customer.getOwnerId();
                        if (EntityType.CUSTOMER.equals(ownerId.getEntityType())) {
                            createCustomerIfNotExists(tenantId, new CustomerId(ownerId.getId()));
                        }
                        boolean created = false;
                        CustomerService customerService = edgeCtx.getCustomerService();
                        Customer customerById = customerService.findCustomerById(tenantId, customerId);
                        if (customerById == null) {
                            created = true;
                        } else {
                            CustomerId tmpCustomerOwnerId = new CustomerId(EntityId.NULL_UUID);
                            if (EntityType.CUSTOMER.equals(ownerId.getEntityType())) {
                                tmpCustomerOwnerId = new CustomerId(ownerId.getId());
                            }
                            changeOwnerIfRequired(tenantId, tmpCustomerOwnerId, customerId);
                        }
                        Optional<Customer> edgeCustomer = customerService.findCustomerByTenantIdAndTitle(customer.getTenantId(), customer.getTitle());
                        edgeCustomer.filter(oldCustomer -> !oldCustomer.getId().equals(customer.getId()))
                                .ifPresent(value -> customerService.deleteCustomer(value.getTenantId(), value.getId()));

                        Customer savedCustomer = customerService.saveCustomer(customer);
                        if (created) {
                            postCreateSteps(savedCustomer);
                        }
                    } finally {
                        customerCreationLock.unlock();
                    }
                    return requestForAdditionalData(tenantId, customerId);
                case ENTITY_DELETED_RPC_MESSAGE:
                    Customer customerById = edgeCtx.getCustomerService().findCustomerById(tenantId, customerId);
                    if (customerById != null) {
                        edgeCtx.getCustomerService().deleteCustomer(tenantId, customerId);
                    }
                    return Futures.immediateFuture(null);
                case UNRECOGNIZED:
                default:
                    return handleUnsupportedMsgType(customerUpdateMsg.getMsgType());
            }
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
    }

    public void createCustomerIfNotExists(TenantId tenantId, EdgeConfiguration edgeConfiguration) {
        CustomerId customerId = safeGetCustomerId(edgeConfiguration.getCustomerIdMSB(), edgeConfiguration.getCustomerIdLSB());
        createCustomerIfNotExists(tenantId, customerId);
    }

    private void createCustomerIfNotExists(TenantId tenantId, CustomerId customerId) {
        Customer customer = edgeCtx.getCustomerService().findCustomerById(tenantId, customerId);
        if (customer == null && customerId != null && !customerId.isNullUid()) {
            customerCreationLock.lock();
            try {
                customer = new Customer();
                customer.setId(customerId);
                customer.setCreatedTime(Uuids.unixTimestamp(customerId.getId()));
                customer.setTenantId(tenantId);
                customer.setTitle("TMP_NAME_" + StringUtils.randomAlphanumeric(10));
                Customer savedCustomer = edgeCtx.getCustomerService().saveCustomer(customer);
                postCreateSteps(savedCustomer);
            } finally {
                customerCreationLock.unlock();
            }
        }
    }

    private void postCreateSteps(Customer savedCustomer) {
        edgeCtx.getEntityGroupService().addEntityToEntityGroupAll(savedCustomer.getTenantId(), savedCustomer.getOwnerId(), savedCustomer.getId());
        edgeCtx.getEntityGroupService().createEntityGroupAll(savedCustomer.getTenantId(), savedCustomer.getId(), EntityType.CUSTOMER);
        edgeCtx.getEntityGroupService().createEntityGroupAll(savedCustomer.getTenantId(), savedCustomer.getId(), EntityType.ASSET);
        edgeCtx.getEntityGroupService().createEntityGroupAll(savedCustomer.getTenantId(), savedCustomer.getId(), EntityType.DEVICE);
        edgeCtx.getEntityGroupService().createEntityGroupAll(savedCustomer.getTenantId(), savedCustomer.getId(), EntityType.ENTITY_VIEW);
        edgeCtx.getEntityGroupService().createEntityGroupAll(savedCustomer.getTenantId(), savedCustomer.getId(), EntityType.EDGE);
        edgeCtx.getEntityGroupService().createEntityGroupAll(savedCustomer.getTenantId(), savedCustomer.getId(), EntityType.DASHBOARD);
        edgeCtx.getEntityGroupService().createEntityGroupAll(savedCustomer.getTenantId(), savedCustomer.getId(), EntityType.USER);
    }

}
