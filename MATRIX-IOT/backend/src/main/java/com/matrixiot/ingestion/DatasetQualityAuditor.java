
package com.matrixiot.ingestion;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;

@Service
public class DatasetQualityAuditor {

    private final CSVParser csvParser = new CSVParser();
    private final DataValidator validator = new DataValidator();

    public DatasetAuditResult audit(Path filePath) throws IOException {

        if (filePath == null) {
            throw new IOException("Dataset path cannot be null.");
        }

        long startTime = System.currentTimeMillis();

        long[] total = {0};
        long[] valid = {0};
        long[] invalid = {0};
        long[] outOfOrder = {0};
        double[] previousTimestamp = {-1};

        Map<String, Long> missingValues = new LinkedHashMap<>();
        Map<String, Long> reasons = new LinkedHashMap<>();
        Map<String, Long> labels = new LinkedHashMap<>();

        csvParser.readInBatches(filePath, (headers, records) -> {

            validator.validateHeaders(headers);

            for (CSVRecord record : records) {

                total[0]++;

                // Count missing values in every CSV column.
                for (String column : headers.keySet()) {

                    try {
                        String value = record.get(column);

                        if (value == null || value.isBlank()) {
                            missingValues.merge(column, 1L, Long::sum);
                        }

                    } catch (IllegalArgumentException exception) {
                        missingValues.merge(column, 1L, Long::sum);
                    }
                }

                // Check chronological ordering.
                try {
                    double timestamp = Double.parseDouble(
                            record.get("ts").trim()
                    );

                    if (Double.isFinite(timestamp) && timestamp >= 0) {

                        if (previousTimestamp[0] >= 0
                                && timestamp < previousTimestamp[0]) {
                            outOfOrder[0]++;
                        }

                        previousTimestamp[0] = timestamp;
                    }

                } catch (Exception ignored) {
                    // Invalid timestamps are reported by the validator.
                }

                // Validate the record and preserve the rejection reason.
                DataValidator.ValidationResult result =
                        validator.validateRecord(record);

                if (result.valid()) {

                    valid[0]++;

                } else {

                    invalid[0]++;

                    reasons.merge(
                            result.reason(),
                            1L,
                            Long::sum
                    );
                }

                // Count labels independently of feature extraction.
                try {
                    String label = record.get("label").trim();

                    if ("0".equals(label)) {
                        labels.merge("Normal (0)", 1L, Long::sum);
                    } else if ("1".equals(label)) {
                        labels.merge("Attack (1)", 1L, Long::sum);
                    } else if (!label.isBlank()) {
                        labels.merge("Other/Invalid", 1L, Long::sum);
                    }

                } catch (Exception ignored) {
                    labels.merge("Missing", 1L, Long::sum);
                }
            }
        });

        long elapsed = System.currentTimeMillis() - startTime;

        double validPercentage = total[0] == 0
                ? 0.0
                : valid[0] * 100.0 / total[0];

        double invalidPercentage = total[0] == 0
                ? 0.0
                : invalid[0] * 100.0 / total[0];

        DatasetAuditResult result = new DatasetAuditResult(
                filePath.toAbsolutePath(),
                total[0],
                valid[0],
                invalid[0],
                validPercentage,
                invalidPercentage,
                Map.copyOf(missingValues),
                Map.copyOf(reasons),
                Map.copyOf(labels),
                outOfOrder[0],
                elapsed
        );

        printReport(result);

        return result;
    }

    private void printReport(DatasetAuditResult result) {

        System.out.println("\n======================================");
        System.out.println("       MATRIX-IoT DATA QUALITY AUDIT");
        System.out.println("======================================");

        System.out.println("Dataset: " + result.datasetPath());
        System.out.println("Total records: " + result.totalRecords());
        System.out.println("Valid records: " + result.validRecords());
        System.out.println("Invalid records: " + result.invalidRecords());

        System.out.printf(
                "Valid percentage: %.2f%%%n",
                result.validPercentage()
        );

        System.out.printf(
                "Invalid percentage: %.2f%%%n",
                result.invalidPercentage()
        );

        System.out.println("\n--- Missing Values ---");
        if (result.missingValuesByColumn().isEmpty()) {
            System.out.println("No missing values detected.");
        } else {
            result.missingValuesByColumn().forEach(
                    (column, count) ->
                            System.out.println(column + ": " + count)
            );
        }

        System.out.println("\n--- Validation Reasons ---");
        if (result.validationReasons().isEmpty()) {
            System.out.println("No invalid records detected.");
        } else {
            result.validationReasons().forEach(
                    (reason, count) ->
                            System.out.println(reason + ": " + count)
            );
        }

        System.out.println("\n--- Label Distribution ---");
        result.labelDistribution().forEach(
                (label, count) ->
                        System.out.println(label + ": " + count)
        );

        System.out.println(
                "\nOut-of-order timestamps: "
                        + result.outOfOrderTimestamps()
        );

        System.out.println(
                "Audit time: " + result.elapsedMillis() + " ms"
        );

        System.out.println("======================================");
    }
}
