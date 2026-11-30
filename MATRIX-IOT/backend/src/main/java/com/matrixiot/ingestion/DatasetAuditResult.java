
package com.matrixiot.ingestion;

import java.nio.file.Path;
import java.util.Map;

public record DatasetAuditResult(
        Path datasetPath,
        long totalRecords,
        long validRecords,
        long invalidRecords,
        double validPercentage,
        double invalidPercentage,
        Map<String, Long> missingValuesByColumn,
        Map<String, Long> validationReasons,
        Map<String, Long> labelDistribution,
        long outOfOrderTimestamps,
        long elapsedMillis
) {}
