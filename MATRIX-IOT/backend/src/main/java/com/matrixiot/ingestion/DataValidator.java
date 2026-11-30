
package com.matrixiot.ingestion;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.csv.CSVRecord;

public class DataValidator {

    private static final Set<String> REQUIRED_COLUMNS = Set.of(
            "ts",
            "src_ip",
            "dst_ip",
            "src_port",
            "dst_port",
            "proto",
            "conn_state",
            "src_bytes",
            "dst_bytes",
            "src_pkts",
            "dst_pkts",
            "duration",
            "label",
            "type"
    );

    public void validateHeaders(Map<String, Integer> headers) {

        if (headers == null || headers.isEmpty()) {
            throw new IllegalArgumentException(
                    "CSV file has no headers."
            );
        }

        Set<String> missingColumns =
                new HashSet<>(REQUIRED_COLUMNS);

        missingColumns.removeAll(headers.keySet());

        if (!missingColumns.isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing required columns: " + missingColumns
            );
        }
    }

    public boolean isValidRecord(CSVRecord record) {
        return validateRecord(record).valid();
    }

    public ValidationResult validateRecord(CSVRecord record) {

        if (record == null || record.size() == 0) {
            return new ValidationResult(
                    false, "Empty CSV record"
            );
        }

        try {
            if (isBlank(record.get("src_ip"))) {
                return invalid("Missing source IP");
            }

            if (isBlank(record.get("dst_ip"))) {
                return invalid("Missing destination IP");
            }

            if (isBlank(record.get("proto"))) {
                return invalid("Missing protocol");
            }

            if (isBlank(record.get("conn_state"))) {
                return invalid("Missing connection state");
            }

            if (isBlank(record.get("type"))) {
                return invalid("Missing traffic type");
            }

            double timestamp = parseNonNegative(
                    record.get("ts"), "timestamp"
            );

            int sourcePort = parseInteger(
                    record.get("src_port"), "source port"
            );

            int destinationPort = parseInteger(
                    record.get("dst_port"), "destination port"
            );

            if (sourcePort < 0 || sourcePort > 65535) {
                return invalid("Source port outside 0-65535");
            }

            if (destinationPort < 0 || destinationPort > 65535) {
                return invalid("Destination port outside 0-65535");
            }

            parseNonNegative(record.get("duration"), "duration");
            parseNonNegative(record.get("src_bytes"), "source bytes");
            parseNonNegative(record.get("dst_bytes"), "destination bytes");

            parseNonNegativeInteger(
                    record.get("src_pkts"), "source packets"
            );

            parseNonNegativeInteger(
                    record.get("dst_pkts"), "destination packets"
            );

            int label = parseInteger(
                    record.get("label"), "label"
            );

            if (label != 0 && label != 1) {
                return invalid("Label must be 0 or 1");
            }

            return new ValidationResult(true, "Valid");

        } catch (Exception exception) {
            return invalid(exception.getMessage() == null
                    ? "Invalid record"
                    : exception.getMessage());
        }
    }

    public ValidationSummary validateBatch(
            List<CSVRecord> records
    ) {

        long valid = 0;
        long invalid = 0;

        for (CSVRecord record : records) {

            if (isValidRecord(record)) {
                valid++;
            } else {
                invalid++;
            }
        }

        return new ValidationSummary(valid, invalid);
    }

    private double parseNonNegative(
            String value,
            String field
    ) {

        if (isBlank(value)) {
            throw new IllegalArgumentException(
                    "Missing " + field
            );
        }

        double number = Double.parseDouble(value.trim());

        if (!Double.isFinite(number) || number < 0) {
            throw new IllegalArgumentException(
                    "Invalid " + field + ": " + value
            );
        }

        return number;
    }

    private long parseNonNegativeInteger(
            String value,
            String field
    ) {

        long number = parseLong(value, field);

        if (number < 0) {
            throw new IllegalArgumentException(
                    "Negative " + field
            );
        }

        return number;
    }

    private int parseInteger(String value, String field) {

        long number = parseLong(value, field);

        if (number < Integer.MIN_VALUE
                || number > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    field + " is outside the integer range"
            );
        }

        return (int) number;
    }

    private long parseLong(String value, String field) {

        if (isBlank(value)) {
            throw new IllegalArgumentException(
                    "Missing " + field
            );
        }

        return Long.parseLong(value.trim());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private ValidationResult invalid(String reason) {
        return new ValidationResult(false, reason);
    }

    public record ValidationResult(
            boolean valid,
            String reason
    ) {}

    public record ValidationSummary(
            long validRecords,
            long invalidRecords
    ) {}
}

