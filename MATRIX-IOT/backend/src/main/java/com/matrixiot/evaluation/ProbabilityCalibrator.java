package com.matrixiot.evaluation;

import java.util.List;

public class ProbabilityCalibrator {

    private double slope = 1.0;
    private double intercept = 0.0;
    private boolean fitted = false;

    public void fit(List<Double> scores, List<Integer> labels) {

        validateData(scores, labels);

        double a = 1.0;
        double b = 0.0;

        for (int iteration = 0; iteration < 100; iteration++) {

            double gradientA = 0.0;
            double gradientB = 0.0;
            double hessianAA = 1e-8;
            double hessianAB = 0.0;
            double hessianBB = 1e-8;

            for (int i = 0; i < scores.size(); i++) {

                double x = scores.get(i);
                double y = labels.get(i);

                double p = sigmoid(a * x + b);
                double error = p - y;
                double variance = p * (1.0 - p);

                gradientA += error * x;
                gradientB += error;

                hessianAA += variance * x * x;
                hessianAB += variance * x;
                hessianBB += variance;
            }

            double determinant =
                    hessianAA * hessianBB
                            - hessianAB * hessianAB;

            if (Math.abs(determinant) < 1e-12) {
                break;
            }

            double deltaA =
                    (hessianBB * gradientA
                            - hessianAB * gradientB) / determinant;

            double deltaB =
                    (-hessianAB * gradientA
                            + hessianAA * gradientB) / determinant;

            a -= deltaA;
            b -= deltaB;

            if (Math.abs(deltaA) < 1e-7
                    && Math.abs(deltaB) < 1e-7) {
                break;
            }
        }

        this.slope = a;
        this.intercept = b;
        this.fitted = true;
    }

    public double calibrate(double rawScore) {

        if (!fitted) {
            throw new IllegalStateException(
                    "Calibrator must be fitted before calibration."
            );
        }

        if (!Double.isFinite(rawScore)) {
            throw new IllegalArgumentException(
                    "Raw score must be finite."
            );
        }

        return sigmoid(slope * rawScore + intercept);
    }

    public double getSlope() {
        return slope;
    }

    public double getIntercept() {
        return intercept;
    }

    public boolean isFitted() {
        return fitted;
    }

    private double sigmoid(double value) {

        if (value >= 0) {
            return 1.0 / (1.0 + Math.exp(-value));
        }

        double exp = Math.exp(value);
        return exp / (1.0 + exp);
    }

    private void validateData(
            List<Double> scores,
            List<Integer> labels
    ) {

        if (scores == null || labels == null
                || scores.size() != labels.size()
                || scores.isEmpty()) {
            throw new IllegalArgumentException(
                    "Scores and labels must be non-empty and equal in size."
            );
        }

        for (int i = 0; i < scores.size(); i++) {

            if (scores.get(i) == null
                    || !Double.isFinite(scores.get(i))) {
                throw new IllegalArgumentException(
                        "Invalid score at index " + i
                );
            }

            Integer label = labels.get(i);

            if (label == null || (label != 0 && label != 1)) {
                throw new IllegalArgumentException(
                        "Labels must be either 0 or 1."
                );
            }
        }
    }
}