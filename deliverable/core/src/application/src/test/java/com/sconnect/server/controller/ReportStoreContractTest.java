// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import com.sconnect.server.common.data.report.ReportTemplate;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.ReportTemplateId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.report.Report;
import com.sconnect.server.common.data.report.ScReportFormat;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.dao.report.ReportService;
import com.sconnect.rule.engine.api.JobManager;
import com.sconnect.server.report.service.ScReportService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.permission.AccessControlService;
import com.sconnect.server.service.security.system.SystemSecurityService;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@code POST /api/v2/report} stores a rendered document. It answered 403 for a tenant
 * administrator until the controller started filling the server-owned fields before the
 * permission check: {@code tenantStandaloneEntityPermissionChecker} compares the entity
 * tenant with the caller's, so an {@code info} part without a tenant could never pass.
 *
 * <p>The test runs the controller method with mocks and a security context, so it needs
 * neither a servlet container nor a database, and it fails if that ordering regresses.
 */
class ReportStoreContractTest {

    private static final TenantId TENANT_ID = TenantId.fromUUID(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final UserId USER_ID = new UserId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final ReportTemplateId TEMPLATE_ID =
            new ReportTemplateId(UUID.fromString("33333333-3333-3333-3333-333333333333"));

    private final ObjectMapper mapper = new ObjectMapper();
    private ReportController controller;
    private ReportService reportService;
    private AccessControlService accessControlService;

    @BeforeEach
    void setUp() throws Exception {
        reportService = mock(ReportService.class);
        accessControlService = mock(AccessControlService.class);
        controller = new ReportController(
                mock(JobManager.class),
                mock(ScReportService.class),
                mock(SystemSecurityService.class));
        inject(controller, "reportService", reportService);
        inject(controller, "accessControlService", accessControlService);

        SecurityUser user = new SecurityUser(USER_ID);
        user.setTenantId(TENANT_ID);
        user.setAuthority(Authority.TENANT_ADMIN);
        user.setEmail("tenant@example.org");
        user.setCustomerId(new CustomerId(CustomerId.NULL_UUID));
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(user, null, "TENANT_ADMIN"));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theStoredReportTakesItsTenantAndAuthorFromTheSession() throws Exception {
        when(reportService.createReport(any(Report.class), any(byte[].class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        controller.createReport(file(), info());

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportService).createReport(captor.capture(), any(byte[].class));
        Report stored = captor.getValue();
        assertThat(stored.getTenantId()).isEqualTo(TENANT_ID);
        assertThat(stored.getUserId()).isEqualTo(USER_ID);
        assertThat(stored.getTemplateId()).isEqualTo(TEMPLATE_ID);
        assertThat(stored.getFormat()).isEqualTo(ScReportFormat.CSV);
        assertThat(stored.getName()).isEqualTo("devices.csv");
    }

    /**
     * The permission check has to see the same tenant, otherwise it denies every caller.
     * Asserting on the entity passed to the check is what pins the ordering.
     */
    @Test
    void thePermissionCheckSeesTheTenantBeforeTheReportIsStored() throws Exception {
        when(reportService.createReport(any(Report.class), any(byte[].class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        controller.createReport(file(), info());

        ArgumentCaptor<Report> checked = ArgumentCaptor.forClass(Report.class);
        verify(accessControlService).checkPermission(
                any(SecurityUser.class), eq(Resource.REPORT), eq(Operation.CREATE), eq(null), checked.capture());
        assertThat(checked.getValue().getTenantId())
                .as("the checker rejects a null tenant, so it must be filled in first")
                .isEqualTo(TENANT_ID);
        assertThat(checked.getValue().getUserId()).isEqualTo(USER_ID);
    }

    /**
     * A report may only be stored for a template of the caller's tenant: the controller
     * does not resolve the template itself, so the foreign key is the guard. What the test
     * pins is that a failure from the service is not swallowed.
     */
    @Test
    void aRejectedStorePropagatesInsteadOfReportingSuccess() {
        when(reportService.createReport(any(Report.class), any(byte[].class)))
                .thenThrow(new IllegalArgumentException("Constraint violation: fk_report_template"));

        assertThatThrownBy(() -> controller.createReport(file(), info()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fk_report_template");
    }

    /**
     * The `info` part is the entity the caller is allowed to describe. Server-owned fields it
     * does send must not win over the session, or one tenant could store a report for another.
     */
    @Test
    void aTenantInTheInfoPartCannotOverrideTheSession() throws Exception {
        when(reportService.createReport(any(Report.class), any(byte[].class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        String foreign = """
                {"name": "devices.csv", "format": "CSV",
                 "templateId": {"entityType": "REPORT_TEMPLATE", "id": "%s"},
                 "tenantId": {"entityType": "TENANT", "id": "99999999-9999-9999-9999-999999999999"},
                 "userId": {"entityType": "USER", "id": "88888888-8888-8888-8888-888888888888"}}
                """.formatted(TEMPLATE_ID.getId());

        controller.createReport(file(), foreign);

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportService).createReport(captor.capture(), any(byte[].class));
        assertThat(captor.getValue().getTenantId()).isEqualTo(TENANT_ID);
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
    }

    /**
     * The document is stored byte for byte: the console uploads what the renderer returned,
     * and the download must give back the same file.
     */
    @Test
    void theDocumentIsPassedThroughUnchanged() throws Exception {
        when(reportService.createReport(any(Report.class), any(byte[].class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        byte[] document = "Name,Active\nThermostat,true\n".getBytes();

        controller.createReport(
                new MockMultipartFile("file", "devices.csv", "text/csv", document), info());

        ArgumentCaptor<byte[]> captor = ArgumentCaptor.forClass(byte[].class);
        verify(reportService).createReport(any(Report.class), captor.capture());
        assertThat(captor.getValue()).isEqualTo(document);
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "devices.csv", "text/csv", "Name,Active\nThermostat,true\n".getBytes());
    }

    private String info() {
        return """
                {"name": "devices.csv", "format": "CSV",
                 "templateId": {"entityType": "REPORT_TEMPLATE", "id": "%s"}}
                """.formatted(TEMPLATE_ID.getId());
    }

    /** The controller inherits its collaborators from {@code BaseController} as fields. */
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
