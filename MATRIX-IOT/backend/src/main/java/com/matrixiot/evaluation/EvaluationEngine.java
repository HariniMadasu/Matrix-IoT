package com.matrixiot.evaluation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class EvaluationEngine {

    private final MetricsCalculator metricsCalculator;
    private final CalibrationEvaluator calibrationEvaluator;
    private final BaselineModels baselineModels;

    public EvaluationEngine() {
        this.metricsCalculator = new MetricsCalculator();
        this.calibrationEvaluator = new CalibrationEvaluator();
        this.baselineModels = new BaselineModels();
    }

    public ExperimentResult evaluate(
            String experimentName,
            List<EvaluationSample> samples,
            double threshold,
            int calibrationBins
    ) {

        if (experimentName == null || experimentName.isBlank()) {
            throw new IllegalArgumentException(
                    "Experiment name is required."
            );
        }

        if (samples == null || samples.isEmpty()) {
            throw new IllegalArgumentException(
                    "Evaluation samples are required."
            );
        }

        List<Integer> labels = new ArrayList<>();
        List<Double> fullModelScores = new ArrayList<>();

        for (EvaluationSample sample : samples) {

            if (sample == null) {
                throw new IllegalArgumentException(
                        "Evaluation sample cannot be null."
                );
            }

            labels.add(sample.label());
            fullModelScores.add(sample.fullModelProbability());
        }

        MetricsCalculator.EvaluationMetrics fullMetrics =
                metricsCalculator.calculate(
                        labels,
                        fullModelScores,
                        threshold
                );

        CalibrationEvaluator.CalibrationResult calibration =
                calibrationEvaluator.evaluate(
                        fullModelScores,
                        labels,
                        calibrationBins
                );

        return new ExperimentResult(
                experimentName,
                samples.size(),
                fullMetrics,
                calibration
        );
    }

    public BaselineComparison compareBaselines(
            List<EvaluationSample> samples,
            Map<String, Double> fixedWeights,
            double threshold
    ) {

        if (samples == null || samples.isEmpty()) {
            throw new IllegalArgumentException(
                    "Evaluation samples are required."
            );
        }

        List<Integer> labels = new ArrayList<>();
        List<Double> fixedScores = new ArrayList<>();
        List<Double> betaScores = new ArrayList<>();
        List<Double> zScores = new ArrayList<>();

        for (EvaluationSample sample : samples) {

            labels.add(sample.label());

            fixedScores.add(
                    baselineModels.fixedWeightedBaseline(
                            sample.features(),
                            fixedWeights
                    )
            );

            betaScores.add(
                    baselineModels.betaReputationBaseline(
                            sample.successes(),
                            sample.failures(),
                            1.0,
                            1.0
                    )
            );

            zScores.add(
                    baselineModels.zScoreBaseline(
                            sample.observedValue(),
                            sample.baselineMean(),
                            sample.baselineStandardDeviation(),
                            3.0
                    )
            );
        }

        return new BaselineComparison(
                metricsCalculator.calculate(
                        labels, fixedScores, threshold
                ),
                metricsCalculator.calculate(
                        labels, betaScores, threshold
                ),
                metricsCalculator.calculate(
                        labels, zScores, threshold
                )
        );
    }

    public record EvaluationSample(
            int label,
            double fullModelProbability,
            Map<String, Double> features,
            long successes,
            long failures,
            double observedValue,
            double baselineMean,
            double baselineStandardDeviation
    ) {}

    public record ExperimentResult(
            String experimentName,
            int sampleCount,
            MetricsCalculator.EvaluationMetrics metrics,
            CalibrationEvaluator.CalibrationResult calibration
    ) {}

    public record BaselineComparison(
            MetricsCalculator.EvaluationMetrics fixedWeighted,
            MetricsCalculator.EvaluationMetrics betaReputation,
            MetricsCalculator.EvaluationMetrics zScore
    ) {}
}