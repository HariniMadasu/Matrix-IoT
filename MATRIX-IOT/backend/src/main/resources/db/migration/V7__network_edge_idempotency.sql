-- Remove duplicate edge records before creating the unique index.
-- Keep the latest record for each source, destination, time and protocol.

DELETE FROM network_edges older
USING network_edges newer
WHERE older.source_device_id = newer.source_device_id
  AND older.target_device_id = newer.target_device_id
  AND older.observed_at = newer.observed_at
  AND COALESCE(older.protocol, '') = COALESCE(newer.protocol, '')
  AND older.id < newer.id;

CREATE UNIQUE INDEX uq_network_edges_source_target_time_protocol
ON network_edges (
    source_device_id,
    target_device_id,
    observed_at,
    protocol
);