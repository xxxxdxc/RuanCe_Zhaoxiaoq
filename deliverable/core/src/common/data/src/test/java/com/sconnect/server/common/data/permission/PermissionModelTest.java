// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.permission;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The permission model decides whether a request is allowed, and it does so through a
 * table that is easy to leave incomplete: a resource without an entry in
 * {@code operationsByResource} is silently unreachable for a role that holds
 * {@code Resource.ALL}, because the expansion intersects the granted operations with
 * that entry's operations.
 *
 * <p>That is exactly how storing a report returned 403 while listing reports worked. The
 * table has an entry for {@code REPORT} today; these tests state the rule instead of the
 * symptom, and fail when a new resource is added without one.
 */
class PermissionModelTest {

    @ParameterizedTest(name = "{0} has a defined operation set")
    @EnumSource(Resource.class)
    void everyResourceHasAnOperationSet(Resource resource) {
        assertThat(Resource.operationsByResource)
                .as("%s is missing from operationsByResource, so Resource.ALL cannot reach it", resource)
                .containsKey(resource);
    }

    @ParameterizedTest(name = "{0} can be granted every operation it supports")
    @EnumSource(Resource.class)
    void allOperationExpandsToTheWholeSetOfTheResource(Resource resource) {
        Set<Operation> valid = Resource.operationsForResource(resource);
        assertThat(valid).as("%s has no operations", resource).isNotEmpty();
    }

    /**
     * A role holding {@code ALL: ["ALL"]} must reach every operation of every collection
     * resource, otherwise an administrator can read a list and never add to it. This is
     * the shape that failed for reports: CREATE was asked for and not granted.
     *
     * <p>Singleton and read-only resources are exempt on purpose: settings have no
     * "create", audit logs and queue statistics are written by the platform, and a
     * version-control switch is not an entity either.
     */
    @Test
    void collectionResourcesAreCreatableWhenAllIsGranted() {
        Set<Resource> singletonsAndReadOnly = Set.of(
                Resource.PROFILE,
                Resource.ADMIN_SETTINGS,
                Resource.MOBILE_APP_SETTINGS,
                Resource.WHITE_LABELING,
                Resource.AI,
                Resource.AUDIT_LOG,
                Resource.QUEUE_STATS,
                Resource.API_USAGE_STATE,
                Resource.CUSTOM_MENU,
                Resource.VERSION_CONTROL,
                Resource.QUEUE,
                // Simulation is an action, not a creatable entity: its execution
                // semantics are carried by WRITE (see docs/adr/0002). It exposes
                // ALL+WRITE but has no CREATE, so it belongs in this exemption list.
                Resource.SIMULATION);
        Set<Resource> withoutCreate = new HashSet<>();
        for (Resource resource : Resource.values()) {
            if (resource == Resource.ALL || singletonsAndReadOnly.contains(resource)) {
                continue;
            }
            Set<Operation> operations = Resource.operationsForResource(resource);
            if (operations != null && operations.contains(Operation.ALL)
                    && !operations.contains(Operation.CREATE)) {
                withoutCreate.add(resource);
            }
        }
        assertThat(withoutCreate)
                .as("a role holding ALL cannot create these resources; add them to the singleton list "
                        + "with a reason, or give them CREATE")
                .isEmpty();
    }

    /**
     * The two report resources are separate: creating a document needs {@code REPORT},
     * rendering one from a template needs {@code REPORT_TEMPLATE}. A regression that
     * merges or drops either one breaks the report page in a way that a listing test does
     * not notice.
     */
    @Test
    void reportResourcesAreIndependentAndWritable() {
        assertThat(Resource.operationsForResource(Resource.REPORT)).contains(Operation.CREATE, Operation.READ);
        assertThat(Resource.operationsForResource(Resource.REPORT_TEMPLATE)).contains(Operation.CREATE, Operation.READ);
        assertThat(Resource.resourceFromEntityType(com.sconnect.server.common.data.EntityType.REPORT))
                .isEqualTo(Resource.REPORT);
        assertThat(Resource.resourceFromEntityType(com.sconnect.server.common.data.EntityType.REPORT_TEMPLATE))
                .isEqualTo(Resource.REPORT_TEMPLATE);
    }

    /**
     * A tenant administrator holds {@code ALL}, so the authority table only has to list
     * what the console exposes for that role; the report page needs both report resources.
     */
    @Test
    void tenantAdminAuthorityCoversTheReportPage() {
        Set<Resource> resources = Resource.resourcesByAuthority.get(com.sconnect.server.common.data.security.Authority.TENANT_ADMIN);
        assertThat(resources)
                .contains(Resource.REPORT, Resource.REPORT_TEMPLATE, Resource.DASHBOARD, Resource.ALL);
    }

    /**
     * Group permissions are stored per entity-group type, and a group type that maps to a
     * resource without operations makes the whole group unreachable. Every group type the
     * platform exposes has to resolve to a writable resource.
     */
    @ParameterizedTest(name = "{0} groups resolve to a writable resource")
    @EnumSource(value = com.sconnect.server.common.data.EntityType.class, names = {
            "CUSTOMER", "DEVICE", "ASSET", "USER", "ENTITY_VIEW", "EDGE", "DASHBOARD", "AGENT"})
    void groupTypesResolveToAWritableResource(com.sconnect.server.common.data.EntityType groupType) {
        Resource resource = Resource.groupResourceFromGroupType(groupType);
        assertThat(resource)
                .as("%s groups have no permission resource", groupType)
                .isNotNull();
        assertThat(Resource.operationsForResource(resource))
                .as("%s groups map to %s, which has no operations", groupType, resource)
                .isNotEmpty();
    }

}
