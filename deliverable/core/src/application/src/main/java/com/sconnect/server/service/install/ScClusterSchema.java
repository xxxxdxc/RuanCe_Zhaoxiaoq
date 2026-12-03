// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.install;

/**
 * The statements that reach {@code sc_cluster} from Java. The DDL is a hand-kept copy of the block in
 * {@code schema-entities.sql}; {@code MigrationIntegrationTest} pins the copies against it.
 */
public final class ScClusterSchema {

    // ORDER BY ... LIMIT 1 so the read stays single-valued on a table that somehow holds more than one row, which
    // no retry could repair.
    public static final String SELECT_CLUSTER_ID_QUERY = "SELECT cluster_id FROM sc_cluster ORDER BY cluster_id LIMIT 1";

    // The NOT EXISTS guard keeps a re-run from minting a second identity; ON CONFLICT DO NOTHING covers another node
    // inserting between this statement's read and its write, and needs the sc_cluster_single_row index to conflict
    // on - the primary key alone cannot collide, since each racing node offers a cluster id of its own.
    public static final String INSERT_CLUSTER_ID_QUERY =
            "INSERT INTO sc_cluster (cluster_id) SELECT ?::uuid WHERE NOT EXISTS (SELECT 1 FROM sc_cluster) ON CONFLICT DO NOTHING";

    public static final String CREATE_CLUSTER_TABLE_QUERY = """
            CREATE TABLE IF NOT EXISTS sc_cluster (
                cluster_id uuid NOT NULL,
                CONSTRAINT sc_cluster_pkey PRIMARY KEY (cluster_id)
            );""";

    // Allows at most one row in the table, no matter how many nodes race to insert.
    public static final String CREATE_CLUSTER_SINGLE_ROW_INDEX_QUERY =
            "CREATE UNIQUE INDEX IF NOT EXISTS sc_cluster_single_row ON sc_cluster ((true));";

    private ScClusterSchema() {
    }

}
