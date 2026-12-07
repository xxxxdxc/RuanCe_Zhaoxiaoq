// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.simulation;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The body of a simulation run request.
 *
 * <p>This type exists for the OpenAPI document only. The controller still parses the raw
 * {@code JsonNode} by hand, because binding to this record would let Jackson turn a
 * malformed body (a number, an array, a JSON null) into a 500 — which testers read as
 * "the simulation kernel is broken" rather than "the request was wrong".
 *
 * <p>Declaring the shape here gives the generated console client a real
 * {@code { case_id: string }} instead of {@code JsonNode}, so a renamed or dropped field
 * fails to compile instead of failing in the browser.
 */
@Schema(description = "Identifies which simulation case to run.")
public record SimulationRunRequest(

        @Schema(description = "Identifier of the simulation case to run, for example ieee9_wscc.",
                example = "ieee9_wscc",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String case_id
) {
}
