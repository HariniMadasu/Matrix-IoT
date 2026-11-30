
package com.matrixiot.service;

import java.sql.Timestamp;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.matrixiot.dto.NetworkConnectionDTO;

@Service
public class NetworkCommunicationQueryService{

    private final JdbcTemplate jdbcTemplate;

    public NetworkCommunicationQueryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<NetworkConnectionDTO> getConnectionsForDevice(Long deviceId) {

        String sql = """
            SELECT
                nc.source_device_id,
                src.ip_address AS source_ip,
                nc.destination_device_id,
                dst.ip_address AS destination_ip,
                nc.protocol,
                SUM(nc.packets) AS total_packets,
                SUM(nc.bytes) AS total_bytes,
                COUNT(*) AS flow_count,
                MAX(nc.last_seen) AS last_seen
            FROM network_communications nc
            JOIN devices src
                ON src.id = nc.source_device_id
            JOIN devices dst
                ON dst.id = nc.destination_device_id
            WHERE nc.source_device_id = ?
               OR nc.destination_device_id = ?
            GROUP BY
                nc.source_device_id,
                src.ip_address,
                nc.destination_device_id,
                dst.ip_address,
                nc.protocol
            ORDER BY total_bytes DESC, total_packets DESC
            LIMIT 500
            """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> {
                    Timestamp timestamp = rs.getTimestamp("last_seen");

                    return new NetworkConnectionDTO(
                            rs.getLong("source_device_id"),
                            rs.getString("source_ip"),
                            rs.getLong("destination_device_id"),
                            rs.getString("destination_ip"),
                            rs.getString("protocol"),
                            rs.getLong("total_packets"),
                            rs.getLong("total_bytes"),
                            rs.getLong("flow_count"),
                            timestamp == null ? null : timestamp.toInstant()
                    );
                },
                deviceId,
                deviceId
        );
    }
}
