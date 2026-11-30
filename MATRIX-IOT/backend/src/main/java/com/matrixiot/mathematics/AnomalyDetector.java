package com.matrixiot.mathematics;

public class AnomalyDetector {

    public Result detect(
            double currentValue,
            double baselineMean,
            double baselineStandardDeviation,
            double threshold
    ) {

        if (!Double.isFinite(currentValue)
                || !Double.isFinite(baselineMean)
                || !Double.isFinite(baselineStandardDeviation)
                || !Double.isFinite(threshold)) {
            throw new IllegalArgumentException(
                    "Inputs must be finite numbers."
            );
        }

        if (baselineStandardDeviation < 0 || threshold <= 0) {
            throw new IllegalArgumentException(
                    "Standard deviation must be non-negative and threshold positive."
            );
        }

        double deviation = currentValue - baselineMean;

        double zScore;

        if (baselineStandardDeviation == 0.0) {
            zScore = deviation == 0.0
                    ? 0.0
                    : Math.copySign(
                            Double.POSITIVE_INFINITY, deviation
                    );
        } else {
            zScore = deviation / baselineStandardDeviation;
        }

        boolean anomalous = Math.abs(zScore) > threshold;

        return new Result(
                currentValue,
                baselineMean,
                zScore,
                anomalous,
                anomalous ? "UNUSUAL_BEHAVIOUR" : "NORMAL_RANGE"
        );
    }

    public record Result(
            double observedValue,
            double baselineMean,
            double zScore,
            boolean anomalous,
            String status
    ) {
    }
}