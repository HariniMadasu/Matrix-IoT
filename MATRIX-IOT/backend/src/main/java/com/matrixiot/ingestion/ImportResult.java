package com.matrixiot.ingestion;

import java.nio.file.Path;

public record ImportResult(
        Path datasetPath,
        long totalRecords,
        long validRecords,
        long invalidRecords,
        long persistedObservations,
        long elapsedMillis
) {

    public double getValidPercentage() {

        if (totalRecords == 0) {
            return 0.0;
        }

        return (validRecords * 100.0) / totalRecords;
    }

    public double getInvalidPercentage() {

        if (totalRecords == 0) {
            return 0.0;
        }

        return (invalidRecords * 100.0) / totalRecords;
    }
}
