package com.matrixiot.mathematics;

public class ConfidenceEstimator {

    private static final double DEFAULT_MINIMUM_EVIDENCE = 30.0;

    public double calculate(
            long observationCount,
            double posteriorVariance,
            double missingDataRatio,
            double baselineStability
    ) {

        if (observationCount < 0) {
            throw new IllegalArgumentException(
                    "Observation count cannot be negative."
            );
        }

        if (!Double.isFinite(posteriorVariance)
                || !Double.isFinite(missingDataRatio)
                || !Double.isFinite(baselineStability)) {
            throw new IllegalArgumentException(
                    "Inputs must be finite."
            );
        }

        if (posteriorVariance < 0
                || missingDataRatio < 0
                || missingDataRatio > 1
                || baselineStability < 0
                || baselineStability > 1) {
            throw new IllegalArgumentException(
                    "Invalid variance, missing-data ratio or stability."
            );
        }

        double evidenceSupport =
                observationCount /
                (observationCount + DEFAULT_MINIMUM_EVIDENCE);

        // For a Beta posterior, variance cannot exceed 0.25.
        double uncertaintyPenalty =
                1.0 - MathematicalUtils.clamp(
                        posteriorVariance / 0.25, 0.0, 1.0
                );

        double dataCompleteness = 1.0 - missingDataRatio;

        double confidence =
                evidenceSupport *
                uncertaintyPenalty *
                dataCompleteness *
                baselineStability;

        return MathematicalUtils.clamp(
                confidence * 100.0, 0.0, 100.0
        );
    }
}