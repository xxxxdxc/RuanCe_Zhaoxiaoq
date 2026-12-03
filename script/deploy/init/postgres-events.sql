-- Databases created once, on first initialisation of the postgres volume.
-- sconnect_events backs SPRING_EVENTS_DATASOURCE_URL, sconnect_edge is the edge
-- runtime's own local database.
CREATE DATABASE sconnect_events;
CREATE DATABASE sconnect_edge;
