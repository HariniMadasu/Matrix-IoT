package com.matrixiot.evaluation;

import java.util.Map;

public class BaselineModels {

    public double fixedWeightedBaseline(
            Map<String, Double> features,
            Map<String, Double> weights
    ) {

        validateMaps(features, weights);

        double weightedSum = 0.0;
        double totalWeight = 0.0;

        for (Map.Entry<String, Double> entry : weights.entrySet()) {

            String featureName = entry.getKey();
            double weight = entry.getValue();

            if (!Double.isFinite(weight) || weight < 0.0) {
                throw new IllegalArgumentException(
                        "Weights must be finite and non-negative."
                );
            }

            Double value = features.get(featureName);

            if (value == null || !Double.isFinite(value)) {
                throw new IllegalArgumentException(
                        "Missing or invalid feature: " + featureName
                );
            }

            weightedSum += weight * clamp(value);
            totalWeight += weight;
        }

        if (totalWeight == 0.0) {
            throw new IllegalArgumentException(
                    "At least one positive weight is required."
            );
        }

        return clamp(weightedSum / totalWeight);
    }

    public double betaReputationBaseline(
            long successes,
            long failures,
            double priorAlpha,
            double priorBeta
    ) {

        if (successes < 0 || failures < 0
                || priorAlpha <= 0 || priorBeta <= 0
                || !Double.isFinite(priorAlpha)
                || !Double.isFinite(priorBeta)) {
            throw new IllegalArgumentException(
                    "Invalid Beta reputation parameters."
            );
        }

        double alpha = priorAlpha + successes;
        double beta = priorBeta + failures;

        double reliability = alpha / (alpha + beta);

        return clamp(1.0 - reliability);
    }

    public double zScoreBaseline(
            double observedValue,
            double baselineMean,
            double baselineStandardDeviation,
            double threshold
    ) {

        if (!Double.isFinite(observedValue)
                || !Double.isFinite(baselineMean)
                || !Double.isFinite(baselineStandardDeviation)
                || !Double.isFinite(threshold)
                || baselineStandardDeviation < 0.0
                || threshold <= 0.0) {
            throw new IllegalArgumentException(
                    "Invalid z-score baseline inputs."
            );
        }

        if (baselineStandardDeviation == 0.0) {
            return observedValue == baselineMean ? 0.0 : 1.0;
        }

        double zScore = Math.abs(
                (observedValue - baselineMean)
                        / baselineStandardDeviation
        );

        return clamp(zScore / threshold);
    }

    private void validateMaps(
            Map<String, Double> features,
            Map<String, Double> weights
    ) {

        if (features == null || weights == null || weights.isEmpty()) {
            throw new IllegalArgumentException(
                    "Features and non-empty weights are required."
            );
        }
    }

    private double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}