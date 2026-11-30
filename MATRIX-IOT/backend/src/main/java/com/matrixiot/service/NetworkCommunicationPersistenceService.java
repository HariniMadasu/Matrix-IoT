
package com.matrixiot.service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matrixiot.ingestion.NetworkFlowRecord;

@Service
public class NetworkCommunicationPersistenceService {

    private final JdbcTemplate jdbcTemplate;

    public NetworkCommunicationPersistenceService(
            JdbcTemplate jdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Deletes previously imported communication records
     * belonging to the specified dataset.
     *
     * This allows a clean full reimport without doubling
     * previously stored flow counts.
     */
    @Transactional
    public void clearDatasetCommunications(String sourceDataset) {

        jdbcTemplate.update(
                """
                DELETE FROM network_communications
                WHERE source_dataset = ?
                """,
                sourceDataset
        );
    }

    /**
     * Persists actual source-to-destination communication
     * records extracted from the dataset.
     */
    @Transactional
    public int saveCommunications(
            Collection<NetworkFlowRecord> flows,
            String sourceDataset
    ) {

        if (flows == null || flows.isEmpty()) {
            return 0;
        }

        if (sourceDataset == null || sourceDataset.isBlank()) {
            throw new IllegalArgumentException(
                    "Source dataset cannot be empty."
            );
        }

        Map<String, DeviceTimes> deviceTimes =
                new LinkedHashMap<>();

        // Collect first-seen and last-seen timestamps
        // for both source and destination devices.
        for (NetworkFlowRecord flow : flows) {

            validateFlow(flow);

            updateDeviceTimes(
                    deviceTimes,
                    flow.sourceIpAddress(),
                    flow.timestamp()
            );

            updateDeviceTimes(
                    deviceTimes,
                    flow.destinationIpAddress(),
                    flow.timestamp()
            );
        }

        // Register or update all devices.
        Map<String, Long> deviceIds =
                new LinkedHashMap<>();

        for (Map.Entry<String, DeviceTimes> entry
                : deviceTimes.entrySet()) {

            DeviceTimes times = entry.getValue();

            Long deviceId = upsertDevice(
                    entry.getKey(),
                    times.firstSeen,
                    times.lastSeen
            );

            deviceIds.put(entry.getKey(), deviceId);
        }

        // Aggregate actual flows by device pair,
        // time window, protocol and ports.
        Map<FlowKey, FlowAggregate> aggregates =
                new LinkedHashMap<>();

        for (NetworkFlowRecord flow : flows) {

            Long sourceId =
                    deviceIds.get(flow.sourceIpAddress());

            Long destinationId =
                    deviceIds.get(flow.destinationIpAddress());

            FlowKey key = new FlowKey(
                    sourceId,
                    destinationId,
                    flow.windowStart(),
                    flow.protocol(),
                    flow.sourcePort(),
                    flow.destinationPort()
            );

            FlowAggregate aggregate =
                    aggregates.computeIfAbsent(
                            key,
                            ignored -> new FlowAggregate()
                    );

            aggregate.flowCount++;

            aggregate.packets = Math.addExact(
                    aggregate.packets,
                    flow.packets()
            );

            aggregate.bytes = Math.addExact(
                    aggregate.bytes,
                    flow.bytes()
            );

            if (aggregate.lastSeen == null
                    || flow.timestamp().isAfter(
                            aggregate.lastSeen
                    )) {

                aggregate.lastSeen = flow.timestamp();
            }
        }

        String sql = """
                INSERT INTO network_communications (
                    source_device_id,
                    destination_device_id,
                    window_start,
                    protocol,
                    source_port,
                    destination_port,
                    flow_count,
                    packets,
                    bytes,
                    last_seen,
                    source_dataset
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)

                ON CONFLICT (
                    source_device_id,
                    destination_device_id,
                    window_start,
                    protocol,
                    source_port,
                    destination_port,
                    source_dataset
                )

                DO UPDATE SET

                    flow_count =
                        network_communications.flow_count
                        + EXCLUDED.flow_count,

                    packets =
                        network_communications.packets
                        + EXCLUDED.packets,

                    bytes =
                        network_communications.bytes
                        + EXCLUDED.bytes,

                    last_seen = GREATEST(
                        network_communications.last_seen,
                        EXCLUDED.last_seen
                    )
                """;

        List<Object[]> arguments = aggregates.entrySet()
                .stream()
                .map(entry -> {

                    FlowKey key = entry.getKey();
                    FlowAggregate value = entry.getValue();

                    return new Object[] {
                            key.sourceDeviceId(),
                            key.destinationDeviceId(),
                            Timestamp.from(key.windowStart()),
                            key.protocol(),
                            key.sourcePort(),
                            key.destinationPort(),
                            value.flowCount,
                            value.packets,
                            value.bytes,
                            Timestamp.from(value.lastSeen),
                            sourceDataset
                    };
                })
                .toList();

        jdbcTemplate.batchUpdate(sql, arguments);

        return aggregates.size();
    }

    /**
     * Validates each flow before persistence.
     */
    private void validateFlow(NetworkFlowRecord flow) {

        if (flow == null) {
            throw new IllegalArgumentException(
                    "Network flow cannot be null."
            );
        }

        if (flow.timestamp() == null) {
            throw new IllegalArgumentException(
                    "Flow timestamp cannot be null."
            );
        }

        if (flow.sourceIpAddress() == null
                || flow.sourceIpAddress().isBlank()) {

            throw new IllegalArgumentException(
                    "Source IP address cannot be empty."
            );
        }

        if (flow.destinationIpAddress() == null
                || flow.destinationIpAddress().isBlank()) {

            throw new IllegalArgumentException(
                    "Destination IP address cannot be empty."
            );
        }

        if (flow.protocol() == null
                || flow.protocol().isBlank()) {

            throw new IllegalArgumentException(
                    "Protocol cannot be empty."
            );
        }

        if (flow.sourcePort() < 0
                || flow.sourcePort() > 65535
                || flow.destinationPort() < 0
                || flow.destinationPort() > 65535) {

            throw new IllegalArgumentException(
                    "Invalid network port."
            );
        }

        if (flow.packets() < 0 || flow.bytes() < 0) {
            throw new IllegalArgumentException(
                    "Packet and byte counts cannot be negative."
            );
        }
    }

    /**
     * Maintains the earliest and latest timestamps
     * for each observed IP address.
     */
    private void updateDeviceTimes(
            Map<String, DeviceTimes> deviceTimes,
            String ipAddress,
            Instant timestamp
    ) {

        DeviceTimes times = deviceTimes.computeIfAbsent(
                ipAddress,
                ignored -> new DeviceTimes(timestamp)
        );

        if (timestamp.isBefore(times.firstSeen)) {
            times.firstSeen = timestamp;
        }

        if (timestamp.isAfter(times.lastSeen)) {
            times.lastSeen = timestamp;
        }
    }

    /**
     * Inserts a device if it does not exist.
     * Otherwise updates its observation timestamps.
     */
    private Long upsertDevice(
            String ipAddress,
            Instant firstSeen,
            Instant lastSeen
    ) {

        String externalDeviceId =
                "ton-iot-network:" + ipAddress;

        String sql = """
                INSERT INTO devices (
                    external_device_id,
                    device_name,
                    device_type,
                    ip_address,
                    status,
                    first_seen,
                    last_seen
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)

                ON CONFLICT (external_device_id)

                DO UPDATE SET

                    ip_address = EXCLUDED.ip_address,

                    first_seen = LEAST(
                        COALESCE(
                            devices.first_seen,
                            EXCLUDED.first_seen
                        ),
                        EXCLUDED.first_seen
                    ),

                    last_seen = GREATEST(
                        COALESCE(
                            devices.last_seen,
                            EXCLUDED.last_seen
                        ),
                        EXCLUDED.last_seen
                    ),

                    updated_at = CURRENT_TIMESTAMP

                RETURNING id
                """;

        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                externalDeviceId,
                "Network device " + ipAddress,
                "NETWORK_OBSERVED",
                ipAddress,
                "UNKNOWN",
                Timestamp.from(firstSeen),
                Timestamp.from(lastSeen)
        );
    }

    /**
     * Identifies one unique communication group.
     */
    private record FlowKey(
            Long sourceDeviceId,
            Long destinationDeviceId,
            Instant windowStart,
            String protocol,
            int sourcePort,
            int destinationPort
    ) {
    }

    /**
     * Accumulates repeated flows in the same group.
     */
    private static class FlowAggregate {

        private long flowCount = 0;
        private long packets = 0;
        private long bytes = 0;
        private Instant lastSeen;
    }

    /**
     * Tracks device observation time boundaries.
     */
    private static class DeviceTimes {

        private Instant firstSeen;
        private Instant lastSeen;

        private DeviceTimes(Instant timestamp) {
            this.firstSeen = timestamp;
            this.lastSeen = timestamp;
        }
    }
}
