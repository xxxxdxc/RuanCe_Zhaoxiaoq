-- Keyspace used by the timeseries backend.
-- The name must match CASSANDRA_KEYSPACE_NAME in the environment files.
CREATE KEYSPACE IF NOT EXISTS sconnect
WITH replication = {
        'class': 'SimpleStrategy',
        'replication_factor': 1
};
