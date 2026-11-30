
package com.matrixiot.ingestion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.apache.commons.csv.CSVRecord;

public class NetworkWindowAggregator {

    private static final long WINDOW_MILLIS = 60_000L;

    private final TreeMap<Long, Map<String, WindowAccumulator>> activeWindows =
            new TreeMap<>();

    private long lastTimestampMillis = Long.MIN_VALUE;

    public List<WindowObservation> add(CSVRecord record) {

        long timestampMillis = parseTimestamp(record.get("ts"));

        if (timestampMillis < lastTimestampMillis) {
            throw new IllegalArgumentException(
                    "CSV timestamps are not chronological. "
                    + "Previous timestamp: "
                    + Instant.ofEpochMilli(lastTimestampMillis)
                    + ", current timestamp: "
                    + Instant.ofEpochMilli(timestampMillis)
            );
        }

        lastTimestampMillis = timestampMillis;

        long windowStartMillis =
                Math.floorDiv(timestampMillis, WINDOW_MILLIS)
                        * WINDOW_MILLIS;

        List<WindowObservation> completed =
                flushBefore(windowStartMillis);

        String sourceIp = record.get("src_ip").trim();

        Map<String, WindowAccumulator> windowDevices =
                activeWindows.computeIfAbsent(
                        windowStartMillis,
                        ignored -> new HashMap<>()
                );

        WindowAccumulator accumulator =
                windowDevices.computeIfAbsent(
                        sourceIp,
                        ignored -> new WindowAccumulator(
                                sourceIp,
                                windowStartMillis
                        )
                );

        accumulator.add(record, timestampMillis);

        return completed;
    }

    public List<WindowObservation> finish() {

        List<WindowObservation> completed = new ArrayList<>();

        while (!activeWindows.isEmpty()) {

            Map.Entry<Long, Map<String, WindowAccumulator>> entry =
                    activeWindows.pollFirstEntry();

            for (WindowAccumulator accumulator : entry.getValue().values()) {
                completed.add(accumulator.toObservation());
            }
        }

        return completed;
    }

    private List<WindowObservation> flushBefore(
            long currentWindowStart
    ) {

        List<WindowObservation> completed = new ArrayList<>();

        while (!activeWindows.isEmpty()
                && activeWindows.firstKey() < currentWindowStart) {

            Map.Entry<Long, Map<String, WindowAccumulator>> entry =
                    activeWindows.pollFirstEntry();

            for (WindowAccumulator accumulator : entry.getValue().values()) {
                completed.add(accumulator.toObservation());
            }
        }

        return completed;
    }

    private long parseTimestamp(String value) {

        double timestamp = Double.parseDouble(value.trim());

        if (!Double.isFinite(timestamp) || timestamp < 0) {
            throw new IllegalArgumentException(
                    "Invalid dataset timestamp: " + value
            );
        }

        return Math.round(timestamp * 1000.0);
    }

    private static long toLong(double value, String field) {

        if (!Double.isFinite(value)
                || value < 0
                || value > Long.MAX_VALUE) {

            throw new IllegalArgumentException(
                    "Invalid numeric value for " + field + ": " + value
            );
        }

        return Math.round(value);
    }

    private static double parseNonNegative(
            CSVRecord record,
            String column
    ) {

        double value = Double.parseDouble(
                record.get(column).trim()
        );

        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(
                    "Invalid value in column " + column
            );
        }

        return value;
    }

    private static double calculateEntropy(
            Map<String, Long> counts
    ) {

        long total = counts.values()
                .stream()
                .mapToLong(Long::longValue)
                .sum();

        if (total == 0) {
            return 0.0;
        }

        double entropy = 0.0;

        for (long count : counts.values()) {

            if (count == 0) {
                continue;
            }

            double probability = (double) count / total;

            entropy -= probability
                    * (Math.log(probability) / Math.log(2));
        }

        return entropy;
    }

    public record WindowObservation(
            String sourceIpAddress,
            Instant windowStart,
            Instant windowEnd,
            double packetRate,
            double averagePacketSize,
            double flowDuration,
            double interArrivalTime,
            double failedConnectionRatio,
            int destinationCount,
            double destinationEntropy,
            Map<String, Object> protocolDistribution,
            long bytesSent,
            long bytesReceived,
            double communicationFrequency,
            Map<String, Object> extractedFeatures,
            String attackLabel
    ) {}

    private static class WindowAccumulator {

        private final String sourceIp;
        private final long windowStartMillis;

        private long flowCount;

        private long totalPackets;
        private long sourcePackets;
        private long destinationPackets;

        private long totalBytesSent;
        private long totalBytesReceived;

        private long failedConnections;

        private double totalDuration;

        private long previousTimestamp = Long.MIN_VALUE;
        private double interArrivalTotal;
        private long interArrivalCount;

        private final Map<String, Long> destinationCounts =
                new HashMap<>();

        private final Map<String, Long> protocolCounts =
                new HashMap<>();

        private final Map<String, Long> typeCounts =
                new HashMap<>();

        private final Map<String, Long> numericLabelCounts =
                new HashMap<>();

        private WindowAccumulator(
                String sourceIp,
                long windowStartMillis
        ) {
            this.sourceIp = sourceIp;
            this.windowStartMillis = windowStartMillis;
        }

        private void add(
                CSVRecord record,
                long timestampMillis
        ) {

            double srcBytes = parseNonNegative(record, "src_bytes");
            double dstBytes = parseNonNegative(record, "dst_bytes");

            double srcPackets = parseNonNegative(record, "src_pkts");
            double dstPackets = parseNonNegative(record, "dst_pkts");

            double duration = parseNonNegative(record, "duration");

            long sent = toLong(srcBytes, "src_bytes");
            long received = toLong(dstBytes, "dst_bytes");

            long sentPackets = toLong(srcPackets, "src_pkts");
            long receivedPackets = toLong(dstPackets, "dst_pkts");

            // Track source and destination packets separately.
            sourcePackets = Math.addExact(
                    sourcePackets,
                    sentPackets
            );

            destinationPackets = Math.addExact(
                    destinationPackets,
                    receivedPackets
            );

            // Calculate total packets.
            long packets = Math.addExact(
                    sentPackets,
                    receivedPackets
            );

            totalBytesSent = Math.addExact(totalBytesSent, sent);
            totalBytesReceived = Math.addExact(totalBytesReceived, received);

            totalPackets = Math.addExact(totalPackets, packets);

            totalDuration += duration;
            flowCount++;

            if (previousTimestamp != Long.MIN_VALUE) {

                interArrivalTotal +=
                        (timestampMillis - previousTimestamp) / 1000.0;

                interArrivalCount++;
            }

            previousTimestamp = timestampMillis;

            String destinationIp = record.get("dst_ip").trim();

            destinationCounts.merge(
                    destinationIp,
                    1L,
                    Long::sum
            );

            String protocol = record.get("proto")
                    .trim()
                    .toLowerCase();

            protocolCounts.merge(
                    protocol,
                    1L,
                    Long::sum
            );

            String connectionState = record.get("conn_state")
                    .trim()
                    .toUpperCase();

            // S0 and REJ represent unsuccessful connection attempts.
            if ("S0".equals(connectionState)
                    || "REJ".equals(connectionState)) {

                failedConnections++;
            }

            String type = record.get("type")
                    .trim()
                    .toLowerCase();

            if (!type.isBlank() && !"-".equals(type)) {
                typeCounts.merge(type, 1L, Long::sum);
            }

            String numericLabel = record.get("label").trim();

            if (!numericLabel.isBlank()) {
                numericLabelCounts.merge(
                        numericLabel,
                        1L,
                        Long::sum
                );
            }
        }

        private WindowObservation toObservation() {

            double totalBytes =
                    (double) totalBytesSent + totalBytesReceived;

            double packetRate = totalPackets / 60.0;

            double averagePacketSize =
                    totalPackets == 0
                            ? 0.0
                            : totalBytes / totalPackets;

            double averageDuration =
                    flowCount == 0
                            ? 0.0
                            : totalDuration / flowCount;

            double interArrivalTime =
                    interArrivalCount == 0
                            ? 0.0
                            : interArrivalTotal / interArrivalCount;

            double failedRatio =
                    flowCount == 0
                            ? 0.0
                            : (double) failedConnections / flowCount;

            double communicationFrequency = flowCount / 60.0;

            double destinationEntropy =
                    calculateEntropy(destinationCounts);

            Map<String, Object> protocolDistribution =
                    new LinkedHashMap<>();

            for (Map.Entry<String, Long> entry :
                    protocolCounts.entrySet()) {

                double proportion =
                        flowCount == 0
                                ? 0.0
                                : (double) entry.getValue() / flowCount;

                protocolDistribution.put(
                        entry.getKey(),
                        proportion
                );
            }

            Map<String, Object> features = new LinkedHashMap<>();

            features.put("flow_count", flowCount);
            features.put("total_packets", totalPackets);
            features.put("source_packets", sourcePackets);
            features.put("destination_packets", destinationPackets);
            features.put("total_bytes", totalBytes);
            features.put("failed_connections", failedConnections);
            features.put("protocol_counts", protocolCounts);
            features.put("destination_counts", destinationCounts);
            features.put("type_counts", typeCounts);
            features.put("numeric_label_counts", numericLabelCounts);
            features.put("average_flow_duration", averageDuration);

            features.put(
                    "source_destination_byte_ratio",
                    totalBytesReceived == 0
                            ? 0.0
                            : (double) totalBytesSent / totalBytesReceived
            );

            // Actual proportion of packets sent by the source.
            features.put(
                    "source_packet_proportion",
                    totalPackets == 0
                            ? 0.0
                            : (double) sourcePackets / totalPackets
            );

            String attackLabel;

            if (typeCounts.size() == 1) {
                attackLabel = typeCounts.keySet()
                        .iterator()
                        .next();
            } else if (typeCounts.size() > 1) {
                attackLabel = "MIXED";
            } else if (numericLabelCounts.size() == 1) {
                attackLabel = numericLabelCounts.keySet()
                        .iterator()
                        .next();
            } else if (numericLabelCounts.size() > 1) {
                attackLabel = "MIXED";
            } else {
                attackLabel = "UNKNOWN";
            }

            Instant start =
                    Instant.ofEpochMilli(windowStartMillis);

            Instant end = start.plusSeconds(60);

            return new WindowObservation(
                    sourceIp,
                    start,
                    end,
                    packetRate,
                    averagePacketSize,
                    averageDuration,
                    interArrivalTime,
                    failedRatio,
                    destinationCounts.size(),
                    destinationEntropy,
                    protocolDistribution,
                    totalBytesSent,
                    totalBytesReceived,
                    communicationFrequency,
                    features,
                    attackLabel
            );
        }
    }
}
