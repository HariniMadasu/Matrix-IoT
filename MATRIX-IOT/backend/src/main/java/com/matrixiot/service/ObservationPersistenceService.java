package com.matrixiot.service;

import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.matrixiot.ingestion.CommunicationEdgeAggregator.EdgeObservation;
import com.matrixiot.ingestion.NetworkWindowAggregator.WindowObservation;

@Service
public class ObservationPersistenceService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public ObservationPersistenceService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public int saveObservations(
            Collection<WindowObservation> observations,
            String sourceDataset
    ) {

        if (observations == null || observations.isEmpty()) {
            return 0;
        }

        Map<String, Long> deviceIds = new LinkedHashMap<>();

        for (WindowObservation observation : observations) {

            String ip = observation.sourceIpAddress();

            deviceIds.computeIfAbsent(
                    ip,
                    ignored -> upsertDevice(
                            ip,
                            observation.windowStart(),
                            observation.windowEnd()
                    )
            );
        }

        String sql = """
                INSERT INTO device_observations (
                    device_id, window_start, window_end,
                    packet_rate, average_packet_size,
                    flow_duration, inter_arrival_time,
                    failed_connection_ratio, destination_count,
                    destination_entropy, protocol_distribution,
                    bytes_sent, bytes_received,
                    communication_frequency, extracted_features,
                    attack_label, source_dataset
                )
                VALUES (
                    ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                    ?::jsonb, ?, ?, ?, ?::jsonb, ?, ?
                )
                ON CONFLICT (
                    device_id, window_start, source_dataset
                )
                DO NOTHING
                """;

        List<Object[]> arguments = new ArrayList<>();

        for (WindowObservation observation : observations) {

            arguments.add(new Object[] {
                    deviceIds.get(observation.sourceIpAddress()),
                    Timestamp.from(observation.windowStart()),
                    Timestamp.from(observation.windowEnd()),
                    observation.packetRate(),
                    observation.averagePacketSize(),
                    observation.flowDuration(),
                    observation.interArrivalTime(),
                    observation.failedConnectionRatio(),
                    observation.destinationCount(),
                    observation.destinationEntropy(),
                    toJson(observation.protocolDistribution()),
                    observation.bytesSent(),
                    observation.bytesReceived(),
                    observation.communicationFrequency(),
                    toJson(observation.extractedFeatures()),
                    observation.attackLabel(),
                    sourceDataset
            });
        }

        return countInserted(jdbcTemplate.batchUpdate(sql, arguments));
    }

    @Transactional
    public int saveEdges(Collection<EdgeObservation> edges) {

        if (edges == null || edges.isEmpty()) {
            return 0;
        }

        Map<String, Long> deviceIds = new LinkedHashMap<>();

        for (EdgeObservation edge : edges) {

            deviceIds.computeIfAbsent(
                    edge.sourceIp(),
                    ip -> upsertDevice(
                            ip,
                            edge.observedAt(),
                            edge.observedAt().plusSeconds(60)
                    )
            );

            deviceIds.computeIfAbsent(
                    edge.destinationIp(),
                    ip -> upsertDevice(
                            ip,
                            edge.observedAt(),
                            edge.observedAt().plusSeconds(60)
                    )
            );
        }

        String sql = """
                INSERT INTO network_edges (
                    source_device_id,
                    target_device_id,
                    observed_at,
                    packet_count,
                    byte_count,
                    communication_frequency,
                    edge_weight,
                    protocol
                )
                VALUES (?, ?, ?, ?, ?, ?, NULL, ?)
                ON CONFLICT (
                    source_device_id,
                    target_device_id,
                    observed_at,
                    protocol
                )
                DO UPDATE SET
                    packet_count = EXCLUDED.packet_count,
                    byte_count = EXCLUDED.byte_count,
                    communication_frequency =
                        EXCLUDED.communication_frequency
                """;

        List<Object[]> arguments = new ArrayList<>();

        for (EdgeObservation edge : edges) {

            arguments.add(new Object[] {
                    deviceIds.get(edge.sourceIp()),
                    deviceIds.get(edge.destinationIp()),
                    Timestamp.from(edge.observedAt()),
                    edge.packetCount(),
                    edge.byteCount(),
                    edge.communicationFrequency(),
                    edge.protocol()
            });
        }

        return countInserted(jdbcTemplate.batchUpdate(sql, arguments));
    }

    private Long upsertDevice(
            String ipAddress,
            java.time.Instant firstSeen,
            java.time.Instant lastSeen
    ) {

        String externalDeviceId = "ton-iot-network:" + ipAddress;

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
                        COALESCE(devices.first_seen, EXCLUDED.first_seen),
                        EXCLUDED.first_seen
                    ),
                    last_seen = GREATEST(
                        COALESCE(devices.last_seen, EXCLUDED.last_seen),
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

    private int countInserted(int[] results) {

        int count = 0;

        for (int result : results) {
            if (result > 0 || result == Statement.SUCCESS_NO_INFO) {
                count++;
            }
        }

        return count;
    }

    private String toJson(Map<String, ?> value) {

        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Could not convert observation features to JSON.",
                    exception
            );
        }
    }
}