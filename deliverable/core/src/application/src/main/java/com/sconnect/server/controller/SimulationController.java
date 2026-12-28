// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.simulation.SimulationRunRequest;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.simulation.SimulationService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import org.slf4j.MDC;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Runs a grid simulation case and returns the result the page renders.
 *
 * <p>The page sends only a case id; the case data itself never leaves the server, so a
 * caller cannot influence the numbers it is being graded on.
 *
 * <p>The response body is the simulation contract verbatim — it is deliberately not
 * wrapped in the platform envelope, because the same JSON is what the Python kernel
 * produces and what the simulation owner documented.
 */
@RestController
@ScCoreComponent
@RequestMapping("/api")
public class SimulationController extends BaseController {

    /** Request-scoped run_id carried to the service/kernel stage log lines (AUD-10). */
    private static final String RUN_ID_MDC_KEY = "run_id";

    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    @ApiOperation(value = "Run a simulation case (runSimulation)",
            notes = "Executes the power flow for the given case and returns the agreed node voltage. " +
                    "Requires the simulation permission, granted to the simulation engineer role as SIMULATION:WRITE.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            description = "The case to run.",
            content = @Content(schema = @Schema(implementation = SimulationRunRequest.class)))
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    @PostMapping(value = "/simulation/run")
    public JsonNode runSimulation(@RequestBody(required = false) JsonNode body) throws SconnectException {
        // Parsed by hand rather than bound to SimulationRunRequest: an unexpected body (a
        // number, an array, a non-object) then falls into this 400 instead of Jackson
        // failing the bind and the platform turning it into a 500 - which testers read as
        // "the simulation kernel is broken". The record above exists only so the OpenAPI
        // document, and therefore the generated console client, sees {case_id: string}
        // rather than JsonNode.
        String caseId = extractCaseId(body);
        SecurityUser currentUser = getCurrentUser();
        checkSimulationAccess(currentUser);

        // run_id is minted here, at request receipt and BEFORE the service call (S1 r2
        // API contract §3.1, AUD-10): the identifier must exist on every path — success,
        // non-converged, and kernel/service failure — so any request can be correlated
        // in the logs. Client-supplied run_id fields are ignored: only case_id is read
        // from the body.
        String runId = UUID.randomUUID().toString();

        // The service and the kernel stage it owns run on this same request thread, so
        // the SLF4J MDC carries run_id into their log lines (kernel-stage correlation,
        // SAD §3.4) without widening the service signature. Removed in finally so no
        // other request on this thread ever inherits it.
        MDC.put(RUN_ID_MDC_KEY, runId);
        long startedAt = System.currentTimeMillis();
        JsonNode result;
        try {
            result = simulationService.run(caseId);
        } catch (SconnectException | RuntimeException e) {
            // AUD-10 failure face: the request-level run_id stays visible when the
            // kernel or service fails, and the failure is rethrown unchanged so the
            // platform status/errorCode mapping (400/31, 404/32, 5xx/GENERAL…) is
            // untouched. userRef only — the email never enters the log (AC04).
            log.warn("Simulation run failed: run_id={}, userRef={}, case={}, error={}",
                    runId, SimulationUserRefMasker.of(currentUser), caseId, e.getMessage());
            throw e;
        } finally {
            MDC.remove(RUN_ID_MDC_KEY);
        }
        long elapsed = System.currentTimeMillis() - startedAt;

        if (result instanceof ObjectNode objectResult) {
            objectResult.put("run_id", runId);
            objectResult.put("elapsed_ms", elapsed);
        }

        // One line per run: this is the record the acceptance run looks up to prove the
        // number on the page came from a real calculation by that user at that moment.
        // The page's run_id equals this line's run_id verbatim (PBI-004/AC01). The
        // acting user appears only as the masked userRef — never the email — per
        // SRS AC04 / AUD-09.
        log.info("Simulation run: run_id={}, userRef={}, case={}, converged={}, node={}, voltage_kv={}, elapsed_ms={}",
                runId,
                SimulationUserRefMasker.of(currentUser), caseId,
                result.path("converged").asBoolean(false),
                result.path("check_node").path("bus_id").asInt(),
                result.path("check_node").path("voltage_kv").asDouble(),
                elapsed);
        return result;
    }

    private String extractCaseId(JsonNode body) throws SconnectException {
        JsonNode node = body != null && body.isObject() ? body.get("case_id") : null;
        if (node == null || !node.isTextual() || node.asText().isBlank()) {
            log.warn("Simulation run rejected: missing or non-string case_id, body={}",
                    body == null ? "null" : body.getNodeType());
            throw new SconnectException("case_id is required and must be a non-empty string",
                    SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        return node.asText();
    }

    /**
     * Server-side permission check for running simulations.
     *
     * <p>Simulation is an action, not an entity, so there is no id to validate against.
     * The check reads the user's generic permissions, which means the {@code 仿真工程师}
     * role must be created as a <b>GENERIC</b> role carrying {@code {"SIMULATION":["WRITE"]}}.
     *
     * <p>A GROUP-type role would not be seen here: group permissions are evaluated per
     * entity group and this endpoint has no entity to look up. Creating the role as
     * GENERIC avoids that entirely and is the documented way to set this up.
     *
     * <p>Plain customer users hold read-only permissions, so they are rejected — which
     * is exactly the behaviour the acceptance run checks. The exception type is Spring
     * Security's on purpose: {@code SconnectErrorResponseHandler} maps it to
     * 403 / PERMISSION_DENIED.
     */
    private void checkSimulationAccess(SecurityUser currentUser) throws SconnectException {
        boolean allowed = currentUser.getUserPermissions() != null
                && currentUser.getUserPermissions().hasGenericPermission(Resource.SIMULATION, Operation.WRITE);
        if (!allowed) {
            // AC04 / AUD-09: the denied account is identified by its masked userRef,
            // never the email.
            log.warn("Simulation run denied: userRef={} lacks SIMULATION:WRITE",
                    SimulationUserRefMasker.of(currentUser));
            throw new AccessDeniedException("Running a simulation requires SIMULATION:WRITE, " +
                    "which the simulation engineer role grants");
        }
    }

}
