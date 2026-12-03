// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.dao.customer.CustomerService;
import com.sconnect.server.dao.dashboard.DashboardService;
import com.sconnect.server.service.entitiy.dashboard.ScDashboardService;
import com.sconnect.server.service.resource.ScResourceService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.permission.AccessControlService;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Sharing a dashboard with a customer is four routes: assign and unassign, for a named
 * customer and for the tenant's public customer. The DAO supported both directions for a
 * long time, the controller did not expose them, and the console therefore answered 404
 * when an operator tried to share a dashboard.
 *
 * <p>The first tests are about the annotation surface (the routes that exist and who may
 * call them), the rest about what each route does with the services.
 */
class CustomerAssignmentRoutesTest {

    private static final TenantId TENANT_ID =
            TenantId.fromUUID(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final DashboardId DASHBOARD_ID =
            new DashboardId(UUID.fromString("44444444-4444-4444-4444-444444444444"));
    private static final CustomerId CUSTOMER_ID =
            new CustomerId(UUID.fromString("55555555-5555-5555-5555-555555555555"));

    private DashboardController controller;
    private DashboardService dashboardService;
    private CustomerService customerService;
    private Dashboard dashboard;

    @BeforeEach
    void setUp() throws Exception {
        dashboardService = mock(DashboardService.class);
        customerService = mock(CustomerService.class);
        controller = new DashboardController(mock(ScDashboardService.class), mock(ScResourceService.class));
        inject(controller, "dashboardService", dashboardService);
        inject(controller, "customerService", customerService);
        inject(controller, "accessControlService", mock(AccessControlService.class));

        SecurityUser user = new SecurityUser(new UserId(UUID.fromString("66666666-6666-6666-6666-666666666666")));
        user.setTenantId(TENANT_ID);
        user.setAuthority(Authority.TENANT_ADMIN);
        user.setEmail("tenant@example.org");
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(user, null, "TENANT_ADMIN"));

        dashboard = new Dashboard(DASHBOARD_ID);
        dashboard.setTenantId(TENANT_ID);
        dashboard.setTitle("Thermostats");
        when(dashboardService.findDashboardById(eq(TENANT_ID), any(DashboardId.class))).thenReturn(dashboard);

        Customer customer = new Customer(CUSTOMER_ID);
        customer.setTenantId(TENANT_ID);
        customer.setTitle("Public");
        when(customerService.findCustomerById(eq(TENANT_ID), any(CustomerId.class))).thenReturn(customer);
    }

    @Test
    void theAssignmentRoutesAreExposedWithTheirVerbs() {
        Map<String, String> postRoutes = routes(PostMapping.class);
        Map<String, String> deleteRoutes = routes(DeleteMapping.class);

        assertThat(postRoutes).containsKey("/customer/{customerId}/dashboard/{dashboardId}");
        assertThat(deleteRoutes).containsKey("/customer/{customerId}/dashboard/{dashboardId}");
        assertThat(postRoutes).containsKey("/customer/public/dashboard/{dashboardId}");
        assertThat(deleteRoutes).containsKey("/customer/public/dashboard/{dashboardId}");
    }

    @Test
    void onlyATenantAdministratorMayShareADashboard() {
        for (Method method : DashboardController.class.getDeclaredMethods()) {
            boolean shares = method.isAnnotationPresent(PostMapping.class) || method.isAnnotationPresent(DeleteMapping.class);
            if (!shares) {
                continue;
            }
            String[] paths = mappingValues(method);
            boolean isAssignment = Arrays.stream(paths).anyMatch(path -> path.contains("dashboard/{dashboardId}")
                    && !path.contains("home"));
            if (!isAssignment) {
                continue;
            }
            PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
            assertThat(preAuthorize)
                    .as("%s shares a dashboard, so it needs an authority check", method.getName())
                    .isNotNull();
            assertThat(preAuthorize.value()).contains("TENANT_ADMIN");
        }
    }

    @Test
    void assigningUsesTheTenantOfTheDashboard() throws Exception {
        controller.assignDashboardToCustomer(CUSTOMER_ID.getId().toString(), DASHBOARD_ID.getId().toString());

        verify(dashboardService).assignDashboardToCustomer(TENANT_ID, DASHBOARD_ID, CUSTOMER_ID);
        verify(dashboardService, never()).unassignDashboardFromCustomer(any(), any(), any());
    }

    @Test
    void unassigningKeepsTheDashboardForTheOtherCustomers() throws Exception {
        controller.unassignDashboardFromCustomer(CUSTOMER_ID.getId().toString(), DASHBOARD_ID.getId().toString());

        verify(dashboardService).unassignDashboardFromCustomer(TENANT_ID, DASHBOARD_ID, CUSTOMER_ID);
        verify(dashboardService, never()).deleteDashboard(any(), any());
    }

    /**
     * The public customer is looked up for the tenant owner, not for the user: the DAO keys
     * it by {@code owner == tenant}, and passing the user id makes every call try to create a
     * second "Public" customer and fail on the unique title.
     */
    @Test
    void thePublicCustomerIsKeyedByTenant() throws Exception {
        Customer publicCustomer = new Customer(CUSTOMER_ID);
        publicCustomer.setTenantId(TENANT_ID);
        when(customerService.findOrCreatePublicCustomer(TENANT_ID, TENANT_ID)).thenReturn(publicCustomer);

        controller.assignDashboardToPublicCustomer(DASHBOARD_ID.getId().toString());

        verify(customerService).findOrCreatePublicCustomer(TENANT_ID, TENANT_ID);
        verify(dashboardService).assignDashboardToCustomer(TENANT_ID, DASHBOARD_ID, CUSTOMER_ID);
    }

    /**
     * Un-publishing a dashboard has to stay possible even when the tenant never created a
     * public customer, and the console calls it on a toggle: the route answers with the
     * dashboard instead of failing.
     */
    @Test
    void unPublishingWithoutAPublicCustomerIsANoOp() throws Exception {
        when(customerService.findPublicCustomer(TENANT_ID, TENANT_ID)).thenReturn(null);

        Dashboard result = controller.unassignDashboardFromPublicCustomer(DASHBOARD_ID.getId().toString());

        assertThat(result).isSameAs(dashboard);
        verify(dashboardService, never()).unassignDashboardFromCustomer(any(), any(), any());
        verify(customerService, never()).findOrCreatePublicCustomer(any(), any());
    }

    @Test
    void anUnknownCustomerIsRejectedBeforeAnythingIsSaved() {
        when(customerService.findCustomerById(eq(TENANT_ID), any(CustomerId.class))).thenReturn(null);

        // The controller answers with the platform's own "not found" instead of a stack
        // trace from the customer service, so the console shows a message it can read.
        assertThat(org.junit.jupiter.api.Assertions.assertThrows(
                Exception.class,
                () -> controller.assignDashboardToCustomer(CUSTOMER_ID.getId().toString(),
                        DASHBOARD_ID.getId().toString())))
                .hasMessageContaining("wasn't found");
        verify(dashboardService, never()).assignDashboardToCustomer(any(), any(), any());
    }

    private Map<String, String> routes(Class<? extends java.lang.annotation.Annotation> annotation) {
        Map<String, String> routes = new HashMap<>();
        for (Method method : DashboardController.class.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(annotation)) {
                continue;
            }
            for (String value : mappingValues(method)) {
                routes.put(value, method.getName());
            }
        }
        return routes;
    }

    private static String[] mappingValues(Method method) {
        PostMapping post = method.getAnnotation(PostMapping.class);
        if (post != null) {
            return post.value().length > 0 ? post.value() : post.path();
        }
        DeleteMapping delete = method.getAnnotation(DeleteMapping.class);
        if (delete != null) {
            return delete.value().length > 0 ? delete.value() : delete.path();
        }
        return new String[0];
    }

    private static void inject(Object target, String name, Object value) throws Exception {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                // keep walking up
            }
        }
        throw new IllegalArgumentException("no field " + name + " on " + target.getClass());
    }

}
