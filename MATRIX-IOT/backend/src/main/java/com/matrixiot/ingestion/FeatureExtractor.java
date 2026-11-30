
package com.matrixiot.ingestion;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.commons.csv.CSVRecord;

public class FeatureExtractor {

    public Map<String, Double> extractFeatures(CSVRecord record) {

        if (record == null) {
            throw new IllegalArgumentException(
                    "CSV record cannot be null"
            );
        }

        double duration = number(record, "duration");
        double sourceBytes = number(record, "src_bytes");
        double destinationBytes = number(record, "dst_bytes");

        double sourcePackets = number(record, "src_pkts");
        double destinationPackets = number(record, "dst_pkts");

        double totalBytes = safeAdd(
                sourceBytes, destinationBytes, "total bytes"
        );

        double totalPackets = safeAdd(
                sourcePackets, destinationPackets, "total packets"
        );

        Map<String, Double> features = new LinkedHashMap<>();

        // 1. Total traffic volume
        features.put("total_bytes", totalBytes);

        // 2. Total packet count
        features.put("total_packets", totalPackets);

        // 3. Average packet size
        features.put(
                "average_packet_size",
                totalPackets > 0
                        ? totalBytes / totalPackets
                        : 0.0
        );

        // 4. Packet rate
        features.put(
                "packet_rate",
                duration > 0
                        ? totalPackets / duration
                        : 0.0
        );

        // 5. Byte rate
        features.put(
                "byte_rate",
                duration > 0
                        ? totalBytes / duration
                        : 0.0
        );

        // 6. Outgoing-to-incoming byte ratio
        features.put(
                "source_destination_byte_ratio",
                sourceBytes / (destinationBytes + 1.0)
        );

        // 7. Source packet proportion
        features.put(
                "source_packet_proportion",
                totalPackets > 0
                        ? sourcePackets / totalPackets
                        : 0.0
        );

        // 8. Connection duration
        features.put("connection_duration", duration);

        // Ensure all calculated features are finite.
        for (Map.Entry<String, Double> entry : features.entrySet()) {

            if (!Double.isFinite(entry.getValue())) {
                throw new IllegalArgumentException(
                        "Non-finite feature: " + entry.getKey()
                );
            }
        }

        return features;
    }

    private double number(CSVRecord record, String column) {

        String value = record.get(column);

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Missing numeric value in " + column
            );
        }

        double result = Double.parseDouble(value.trim());

        if (!Double.isFinite(result) || result < 0) {
            throw new IllegalArgumentException(
                    "Invalid numeric value in " + column
            );
        }

        return result;
    }

    private double safeAdd(
            double first,
            double second,
            String field
    ) {

        double result = first + second;

        if (!Double.isFinite(result)) {
            throw new IllegalArgumentException(
                    "Numeric overflow while calculating " + field
            );
        }

        return result;
    }
}


