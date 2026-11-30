package com.matrixiot.mathematics;

import java.util.ArrayList;
import java.util.List;

public class TemporalAnalyzer {

    public List<Double> calculateEWMA(
            List<Double> observations,
            double lambda
    ) {

        if (lambda <= 0.0 || lambda > 1.0) {
            throw new IllegalArgumentException(
                    "Lambda must be greater than 0 and at most 1."
            );
        }

        List<Double> result = new ArrayList<>();

        if (observations == null || observations.isEmpty()) {
            return result;
        }

        double previous = observations.get(0);

        result.add(previous);

        for (int i = 1; i < observations.size(); i++) {

            double current = observations.get(i);

            double updated =
                    lambda * current +
                    (1.0 - lambda) * previous;

            result.add(updated);
            previous = updated;
        }

        return result;
    }

    public CusumResult calculateCUSUM(
            List<Double> observations,
            double baselineMean,
            double allowance,
            double threshold
    ) {

        if (allowance < 0 || threshold <= 0) {
            throw new IllegalArgumentException(
                    "Allowance must be non-negative and threshold positive."
            );
        }

        double positive = 0.0;
        double negative = 0.0;
        double maximumPositive = 0.0;
        double maximumNegative = 0.0;

        int firstPositiveDetection = -1;
        int firstNegativeDetection = -1;

        if (observations != null) {

            for (int i = 0; i < observations.size(); i++) {

                double difference =
                        observations.get(i) - baselineMean;

                positive = Math.max(
                        0.0, positive + difference - allowance
                );

                negative = Math.max(
                        0.0, negative - difference - allowance
                );

                maximumPositive = Math.max(
                        maximumPositive, positive
                );

                maximumNegative = Math.max(
                        maximumNegative, negative
                );

                if (firstPositiveDetection == -1
                        && positive > threshold) {
                    firstPositiveDetection = i;
                }

                if (firstNegativeDetection == -1
                        && negative > threshold) {
                    firstNegativeDetection = i;
                }
            }
        }

        return new CusumResult(
                maximumPositive,
                maximumNegative,
                firstPositiveDetection,
                firstNegativeDetection,
                firstPositiveDetection != -1
                        || firstNegativeDetection != -1
        );
    }

    public record CusumResult(
            double maximumPositiveCUSUM,
            double maximumNegativeCUSUM,
            int firstPositiveDetectionIndex,
            int firstNegativeDetectionIndex,
            boolean changeDetected
    ) {
    }
}