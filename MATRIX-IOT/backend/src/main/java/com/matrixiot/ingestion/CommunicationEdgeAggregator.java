package com.matrixiot.ingestion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.apache.commons.csv.CSVRecord;

public class CommunicationEdgeAggregator {

    private static final long WINDOW_MILLIS = 60_000L;

    private final TreeMap<Long, Map<EdgeKey, EdgeAccumulator>> windows =
            new TreeMap<>();

    private long lastTimestampMillis = Long.MIN_VALUE;

    public List<EdgeObservation> add(CSVRecord record) {

        long timestamp = Math.round(
                Double.parseDouble(record.get("ts").trim()) * 1000.0
        );

        if (timestamp < lastTimestampMillis) {
            throw new IllegalArgumentException(
                    "Communication edge timestamps are not chronological."
            );
        }

        lastTimestampMillis = timestamp;

        long windowStart =
                Math.floorDiv(timestamp, WINDOW_MILLIS) * WINDOW_MILLIS;

        List<EdgeObservation> completed = flushBefore(windowStart);

        String source = record.get("src_ip").trim();
        String destination = record.get("dst_ip").trim();
        String protocol = record.get("proto").trim().toLowerCase();

        if (source.equals(destination)) {
            return completed;
        }

        EdgeKey key = new EdgeKey(source, destination, protocol);

        Map<EdgeKey, EdgeAccumulator> active =
                windows.computeIfAbsent(
                        windowStart,
                        ignored -> new HashMap<>()
                );

        EdgeAccumulator accumulator =
                active.computeIfAbsent(
                        key,
                        ignored -> new EdgeAccumulator(
                                source,
                                destination,
                                protocol,
                                windowStart
                        )
                );

        accumulator.add(record);

        return completed;
    }

    public List<EdgeObservation> finish() {

        List<EdgeObservation> completed = new ArrayList<>();

        while (!windows.isEmpty()) {

            Map.Entry<Long, Map<EdgeKey, EdgeAccumulator>> entry =
                    windows.pollFirstEntry();

            for (EdgeAccumulator accumulator : entry.getValue().values()) {
                completed.add(accumulator.toObservation());
            }
        }

        return completed;
    }

    private List<EdgeObservation> flushBefore(long currentWindow) {

        List<EdgeObservation> completed = new ArrayList<>();

        while (!windows.isEmpty()
                && windows.firstKey() < currentWindow) {

            Map.Entry<Long, Map<EdgeKey, EdgeAccumulator>> entry =
                    windows.pollFirstEntry();

            for (EdgeAccumulator accumulator : entry.getValue().values()) {
                completed.add(accumulator.toObservation());
            }
        }

        return completed;
    }

    public record EdgeObservation(
            String sourceIp,
            String destinationIp,
            Instant observedAt,
            long packetCount,
            long byteCount,
            long flowCount,
            double communicationFrequency,
            String protocol
    ) {}

    private record EdgeKey(
            String source,
            String destination,
            String protocol
    ) {}

    private static class EdgeAccumulator {

        private final String source;
        private final String destination;
        private final String protocol;
        private final long windowStart;

        private long packets;
        private long bytes;
        private long flows;

        private EdgeAccumulator(
                String source,
                String destination,
                String protocol,
                long windowStart
        ) {
            this.source = source;
            this.destination = destination;
            this.protocol = protocol;
            this.windowStart = windowStart;
        }

        private void add(CSVRecord record) {

            long sourcePackets = parseLong(record, "src_pkts");
            long destinationPackets = parseLong(record, "dst_pkts");

            long sourceBytes = parseLong(record, "src_bytes");
            long destinationBytes = parseLong(record, "dst_bytes");

            packets = Math.addExact(
                    packets,
                    Math.addExact(sourcePackets, destinationPackets)
            );

            bytes = Math.addExact(
                    bytes,
                    Math.addExact(sourceBytes, destinationBytes)
            );

            flows = Math.addExact(flows, 1);
        }

        private EdgeObservation toObservation() {

            return new EdgeObservation(
                    source,
                    destination,
                    Instant.ofEpochMilli(windowStart),
                    packets,
                    bytes,
                    flows,
                    flows / 60.0,
                    protocol
            );
        }

        private static long parseLong(
                CSVRecord record,
                String column
        ) {

            double value = Double.parseDouble(
                    record.get(column).trim()
            );

            if (!Double.isFinite(value)
                    || value < 0
                    || value > Long.MAX_VALUE) {

                throw new IllegalArgumentException(
                        "Invalid edge value in column: " + column
                );
            }

            return Math.round(value);
        }
    }
}