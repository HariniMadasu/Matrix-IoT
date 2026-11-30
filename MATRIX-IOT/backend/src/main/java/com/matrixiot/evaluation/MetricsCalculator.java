package com.matrixiot.evaluation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MetricsCalculator {

    public EvaluationMetrics calculate(
            List<Integer> labels,
            List<Double> probabilities,
            double threshold
    ) {

        validate(labels, probabilities, threshold);

        int tp = 0;
        int tn = 0;
        int fp = 0;
        int fn = 0;

        double brierSum = 0.0;

        for (int i = 0; i < labels.size(); i++) {

            int actual = labels.get(i);
            double probability = probabilities.get(i);

            int predicted = probability >= threshold ? 1 : 0;

            if (actual == 1 && predicted == 1) {
                tp++;
            } else if (actual == 0 && predicted == 0) {
                tn++;
            } else if (actual == 0) {
                fp++;
            } else {
                fn++;
            }

            double error = probability - actual;
            brierSum += error * error;
        }

        int total = labels.size();

        double accuracy = divide(tp + tn, total);
        double precision = divide(tp, tp + fp);
        double recall = divide(tp, tp + fn);

        double f1 = precision + recall == 0.0
                ? 0.0
                : 2.0 * precision * recall
                / (precision + recall);

        double falsePositiveRate = divide(fp, fp + tn);

        double rocAuc = calculateRocAuc(labels, probabilities);
        double prAuc = calculatePrAuc(labels, probabilities);

        return new EvaluationMetrics(
                tp,
                tn,
                fp,
                fn,
                accuracy,
                precision,
                recall,
                f1,
                falsePositiveRate,
                rocAuc,
                prAuc,
                brierSum / total
        );
    }

    private double calculateRocAuc(
            List<Integer> labels,
            List<Double> probabilities
    ) {

        int positives = 0;
        int negatives = 0;

        for (int label : labels) {
            if (label == 1) positives++;
            else negatives++;
        }

        if (positives == 0 || negatives == 0) {
            return Double.NaN;
        }

        double rankSum = 0.0;

        List<Integer> indices = new ArrayList<>();

        for (int i = 0; i < probabilities.size(); i++) {
            indices.add(i);
        }

        indices.sort(Comparator.comparingDouble(probabilities::get));

        int start = 0;

        while (start < indices.size()) {

            int end = start + 1;
            double score = probabilities.get(indices.get(start));

            while (end < indices.size()
                    && Double.compare(
                            probabilities.get(indices.get(end)),
                            score
                    ) == 0) {
                end++;
            }

            double averageRank =
                    ((start + 1) + end) / 2.0;

            for (int position = start; position < end; position++) {

                if (labels.get(indices.get(position)) == 1) {
                    rankSum += averageRank;
                }
            }

            start = end;
        }

        return (rankSum
                - positives * (positives + 1) / 2.0)
                / (positives * (double) negatives);
    }

    private double calculatePrAuc(
            List<Integer> labels,
            List<Double> probabilities
    ) {

        int positives = 0;

        for (int label : labels) {
            if (label == 1) positives++;
        }

        if (positives == 0) {
            return Double.NaN;
        }

        List<Integer> indices = new ArrayList<>();

        for (int i = 0; i < probabilities.size(); i++) {
            indices.add(i);
        }

        indices.sort(
                Comparator.comparingDouble(
                        (Integer i) -> probabilities.get(i)
                ).reversed()
        );

        int tp = 0;
        int fp = 0;

        double previousRecall = 0.0;
        double previousPrecision = 1.0;
        double area = 0.0;

        int position = 0;

        while (position < indices.size()) {

            double currentScore =
                    probabilities.get(indices.get(position));

            int end = position;

            while (end < indices.size()
                    && Double.compare(
                            probabilities.get(indices.get(end)),
                            currentScore
                    ) == 0) {

                if (labels.get(indices.get(end)) == 1) {
                    tp++;
                } else {
                    fp++;
                }

                end++;
            }

            double recall = (double) tp / positives;
            double precision = divide(tp, tp + fp);

            area += (recall - previousRecall)
                    * (precision + previousPrecision) / 2.0;

            previousRecall = recall;
            previousPrecision = precision;

            position = end;
        }

        return area;
    }

    private double divide(double numerator, double denominator) {
        return denominator == 0.0 ? 0.0 : numerator / denominator;
    }

    private void validate(
            List<Integer> labels,
            List<Double> probabilities,
            double threshold
    ) {

        if (labels == null || probabilities == null
                || labels.isEmpty()
                || labels.size() != probabilities.size()) {
            throw new IllegalArgumentException(
                    "Labels and probabilities must be non-empty and equal in size."
            );
        }

        if (!Double.isFinite(threshold)
                || threshold < 0.0 || threshold > 1.0) {
            throw new IllegalArgumentException(
                    "Threshold must be between 0 and 1."
            );
        }

        for (int i = 0; i < labels.size(); i++) {

            Integer label = labels.get(i);
            Double probability = probabilities.get(i);

            if (label == null || (label != 0 && label != 1)) {
                throw new IllegalArgumentException(
                        "Labels must be 0 or 1."
                );
            }

            if (probability == null
                    || !Double.isFinite(probability)
                    || probability < 0.0
                    || probability > 1.0) {
                throw new IllegalArgumentException(
                        "Probabilities must be between 0 and 1."
                );
            }
        }
    }

    public record EvaluationMetrics(
            int truePositives,
            int trueNegatives,
            int falsePositives,
            int falseNegatives,
            double accuracy,
            double precision,
            double recall,
            double f1Score,
            double falsePositiveRate,
            double rocAuc,
            double prAuc,
            double brierScore
    ) {}
}