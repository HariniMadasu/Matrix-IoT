package com.matrixiot.evaluation;

import java.util.ArrayList;
import java.util.List;

public class CalibrationEvaluator {

    public CalibrationResult evaluate(
            List<Double> probabilities,
            List<Integer> labels,
            int numberOfBins
    ) {

        validate(probabilities, labels, numberOfBins);

        int total = probabilities.size();

        double brierSum = 0.0;
        double ece = 0.0;
        double mce = 0.0;

        // Calculate Brier score exactly once per observation.
        for (int i = 0; i < total; i++) {
            double error = probabilities.get(i) - labels.get(i);
            brierSum += error * error;
        }

        List<BinResult> bins = new ArrayList<>();

        for (int bin = 0; bin < numberOfBins; bin++) {

            double lower = (double) bin / numberOfBins;
            double upper = (double) (bin + 1) / numberOfBins;

            int count = 0;
            double confidenceSum = 0.0;
            double accuracySum = 0.0;

            for (int i = 0; i < total; i++) {

                double probability = probabilities.get(i);
                int label = labels.get(i);

                boolean belongsToBin =
                        probability >= lower
                                && (probability < upper
                                || (bin == numberOfBins - 1
                                && probability <= upper));

                if (belongsToBin) {
                    count++;
                    confidenceSum += probability;
                    accuracySum += label;
                }
            }

            if (count == 0) {
                bins.add(new BinResult(
                        lower, upper, 0, 0.0, 0.0, 0.0
                ));
                continue;
            }

            double averageConfidence = confidenceSum / count;
            double averageAccuracy = accuracySum / count;

            double calibrationError =
                    Math.abs(averageConfidence - averageAccuracy);

            ece += ((double) count / total) * calibrationError;
            mce = Math.max(mce, calibrationError);

            bins.add(new BinResult(
                    lower,
                    upper,
                    count,
                    averageConfidence,
                    averageAccuracy,
                    calibrationError
            ));
        }

        return new CalibrationResult(
                brierSum / total,
                ece,
                mce,
                bins
        );
    }

    private void validate(
            List<Double> probabilities,
            List<Integer> labels,
            int numberOfBins
    ) {

        if (probabilities == null || labels == null
                || probabilities.isEmpty()
                || probabilities.size() != labels.size()) {
            throw new IllegalArgumentException(
                    "Probabilities and labels must be non-empty and equal in size."
            );
        }

        if (numberOfBins < 2) {
            throw new IllegalArgumentException(
                    "At least two calibration bins are required."
            );
        }

        for (int i = 0; i < probabilities.size(); i++) {

            Double probability = probabilities.get(i);
            Integer label = labels.get(i);

            if (probability == null
                    || !Double.isFinite(probability)
                    || probability < 0.0
                    || probability > 1.0) {
                throw new IllegalArgumentException(
                        "Invalid probability at index " + i
                );
            }

            if (label == null || (label != 0 && label != 1)) {
                throw new IllegalArgumentException(
                        "Labels must be 0 or 1."
                );
            }
        }
    }

    public record BinResult(
            double lowerBound,
            double upperBound,
            int sampleCount,
            double averageConfidence,
            double observedAccuracy,
            double calibrationError
    ) {}

    public record CalibrationResult(
            double brierScore,
            double expectedCalibrationError,
            double maximumCalibrationError,
            List<BinResult> bins
    ) {}
}