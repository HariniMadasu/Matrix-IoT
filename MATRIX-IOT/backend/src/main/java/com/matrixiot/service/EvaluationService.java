
package com.matrixiot.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matrixiot.evaluation.BaselineModels;
import com.matrixiot.evaluation.MetricsCalculator;
import com.matrixiot.evaluation.MetricsCalculator.EvaluationMetrics;
import com.matrixiot.model.ExperimentRun;
import com.matrixiot.repository.ExperimentRepository;

@Service
public class EvaluationService {

    private static final String MODEL_NAME =
            "MATRIX-IoT Trust Model";

    private static final String FIXED_WEIGHT_MODEL =
            "Fixed-Weight Baseline";

    private static final String BETA_MODEL =
            "Beta-Reputation Baseline";

    private static final String Z_SCORE_MODEL =
            "Z-Score Baseline";

    private static final double BETA_PRIOR_ALPHA = 1.0;
    private static final double BETA_PRIOR_BETA = 1.0;
    private static final double Z_SCORE_THRESHOLD = 3.0;

    private static final Map<String, Double> FIXED_WEIGHTS =
            Map.of(
                    "failure_ratio", 0.55,
                    "packet_anomaly", 0.25,
                    "destination_entropy", 0.20
            );

    private final JdbcTemplate jdbcTemplate;
    private final ExperimentRepository experimentRepository;
    private final MetricsCalculator metricsCalculator;
    private final BaselineModels baselineModels;

    public EvaluationService(
            JdbcTemplate jdbcTemplate,
            ExperimentRepository experimentRepository) {

        this.jdbcTemplate = jdbcTemplate;
        this.experimentRepository = experimentRepository;
        this.metricsCalculator = new MetricsCalculator();
        this.baselineModels = new BaselineModels();
    }

    @Transactional
    public EvaluationRunResult runEvaluation(
            String datasetName,
            double threshold) {

        validateInputs(datasetName, threshold);

        List<DeviceEvaluationRow> rows =
                loadEvaluationRows(datasetName);

        if (rows.isEmpty()) {
            throw new IllegalStateException(
                    "No devices with both labels and trust assessments "
                    + "were found for dataset: " + datasetName
            );
        }

        List<Integer> labels = new ArrayList<>();

        List<Double> matrixScores = new ArrayList<>();
        List<Double> fixedWeightScores = new ArrayList<>();
        List<Double> betaScores = new ArrayList<>();
        List<Double> zScores = new ArrayList<>();

        int attackDevices = 0;
        int normalDevices = 0;

        for (DeviceEvaluationRow row : rows) {

            int label = row.attackFlows() > 0 ? 1 : 0;

            if (label == 1) {
                attackDevices++;
            } else {
                normalDevices++;
            }

            validateTrustScore(row);

            labels.add(label);

            // MATRIX-IoT: higher score means greater attack suspicion.
            matrixScores.add(1.0 - row.trustScore() / 100.0);

            // Fixed-weight baseline.
            Map<String, Double> features = new LinkedHashMap<>();

            features.put(
                    "failure_ratio",
                    clamp(row.averageFailureRatio())
            );

            double packetAnomaly =
                    row.packetRateP95() <= 0.0
                            ? (row.averagePacketRate() > 0.0 ? 1.0 : 0.0)
                            : clamp(
                                    row.averagePacketRate()
                                            / row.packetRateP95()
                            );

            features.put("packet_anomaly", packetAnomaly);

            double entropyAnomaly =
                    row.maximumDestinationEntropy() <= 0.0
                            ? 0.0
                            : clamp(
                                    row.averageDestinationEntropy()
                                            / row.maximumDestinationEntropy()
                            );

            features.put("destination_entropy", entropyAnomaly);

            fixedWeightScores.add(
                    baselineModels.fixedWeightedBaseline(
                            features,
                            FIXED_WEIGHTS
                    )
            );

            // Beta-reputation baseline.
            betaScores.add(
                    baselineModels.betaReputationBaseline(
                            row.positiveEvidence(),
                            row.negativeEvidence(),
                            BETA_PRIOR_ALPHA,
                            BETA_PRIOR_BETA
                    )
            );

            // Z-score baseline: device packet rate versus the
            // distribution of device-level average packet rates.
            zScores.add(
                    baselineModels.zScoreBaseline(
                            row.averagePacketRate(),
                            row.globalMeanPacketRate(),
                            row.globalPacketRateStandardDeviation(),
                            Z_SCORE_THRESHOLD
                    )
            );
        }

        if (attackDevices == 0 || normalDevices == 0) {
            throw new IllegalStateException(
                    "Evaluation requires both attack-exposed "
                    + "and normal-only devices."
            );
        }

        // Calculate metrics for all four models using the same labels.
        EvaluationMetrics matrixMetrics =
                metricsCalculator.calculate(
                        labels, matrixScores, threshold
                );

        EvaluationMetrics fixedMetrics =
                metricsCalculator.calculate(
                        labels, fixedWeightScores, threshold
                );

        EvaluationMetrics betaMetrics =
                metricsCalculator.calculate(
                        labels, betaScores, threshold
                );

        EvaluationMetrics zMetrics =
                metricsCalculator.calculate(
                        labels, zScores, threshold
                );

        // Create one experiment for the complete comparison.
        ExperimentRun experiment = new ExperimentRun();

        experiment.setExperimentName(
                "ToN-IoT Comparative Model Evaluation"
        );

        experiment.setExperimentType(
                "RETROSPECTIVE_DEVICE_ASSOCIATION"
        );

        experiment.setDatasetName(datasetName);

        Map<String, Object> configuration =
                new LinkedHashMap<>();

        configuration.put("threshold", threshold);
        configuration.put("evaluationUnit", "device");
        configuration.put("evaluatedDevices", rows.size());

        configuration.put(
                "groundTruth",
                "Attack-exposed if at least one original "
                + "attack-labelled flow exists."
        );

        configuration.put(
                "scoreDirection",
                "Higher score means greater attack suspicion."
        );

        configuration.put(
                "models",
                List.of(
                        MODEL_NAME,
                        FIXED_WEIGHT_MODEL,
                        BETA_MODEL,
                        Z_SCORE_MODEL
                )
        );

        configuration.put(
                "fixedWeightConfiguration",
                FIXED_WEIGHTS
        );

        configuration.put(
                "fixedWeightFeatures",
                "Failed connection ratio, normalized packet rate, "
                + "and normalized destination entropy."
        );

        configuration.put(
                "betaConfiguration",
                "Beta reputation with alpha=1 and beta=1. "
                + "Positive and negative behavioural evidence "
                + "are taken from the stored trust assessment."
        );

        configuration.put(
                "betaLimitation",
                "The Beta baseline reuses behavioural evidence "
                + "from the trust assessment and is therefore "
                + "a component-level comparator."
        );

        configuration.put(
                "zScoreConfiguration",
                "Absolute device-level average packet-rate deviation "
                + "from the dataset-wide device distribution, "
                + "normalized using a threshold of 3 standard deviations."
        );

        configuration.put(
                "brierScore",
                "Not reported because model scores are ranking scores "
                + "and are not established as calibrated probabilities."
        );

        configuration.put(
                "limitation",
                "Retrospective device-level association with "
                + "attack-labelled traffic. This is not proof of "
                + "device compromise or real-time detection. "
                + "The observations and latest trust assessments "
                + "are not time-aligned."
        );

        configuration.put("attackExposedDevices", attackDevices);
        configuration.put("normalOnlyDevices", normalDevices);

        experiment.setConfiguration(configuration);
        experiment.setStatus("RUNNING");
        experiment.setStartedAt(Instant.now());

        experiment = experimentRepository.save(experiment);

        Long experimentId = experiment.getId();

        // Save metrics for every model under the same experiment ID.
        saveModelMetrics(experimentId, MODEL_NAME, matrixMetrics);
        saveModelMetrics(experimentId, FIXED_WEIGHT_MODEL, fixedMetrics);
        saveModelMetrics(experimentId, BETA_MODEL, betaMetrics);
        saveModelMetrics(experimentId, Z_SCORE_MODEL, zMetrics);

        experiment.setStatus("COMPLETED");
        experiment.setCompletedAt(Instant.now());

        experimentRepository.save(experiment);

        Map<String, EvaluationMetricsResponse> comparisons =
                new LinkedHashMap<>();

        comparisons.put(
                FIXED_WEIGHT_MODEL,
                toResponse(fixedMetrics)
        );

        comparisons.put(
                BETA_MODEL,
                toResponse(betaMetrics)
        );

        comparisons.put(
                Z_SCORE_MODEL,
                toResponse(zMetrics)
        );

        return new EvaluationRunResult(
                experimentId,
                datasetName,
                rows.size(),
                attackDevices,
                normalDevices,
                threshold,
                toResponse(matrixMetrics),
                comparisons,
                "All four models were evaluated on the same "
                + "device-level ground truth. Higher scores indicate "
                + "greater attack suspicion. Results are retrospective "
                + "association metrics, not proof of compromise "
                + "or real-time detection."
        );
    }

    private void validateInputs(
            String datasetName,
            double threshold) {

        if (datasetName == null || datasetName.isBlank()) {
            throw new IllegalArgumentException(
                    "Dataset name is required."
            );
        }

        if (!Double.isFinite(threshold)
                || threshold < 0.0
                || threshold > 1.0) {
            throw new IllegalArgumentException(
                    "Threshold must be between 0 and 1."
            );
        }
    }

    private void validateTrustScore(DeviceEvaluationRow row) {

        if (!Double.isFinite(row.trustScore())
                || row.trustScore() < 0.0
                || row.trustScore() > 100.0) {

            throw new IllegalStateException(
                    "Invalid trust score for device "
                    + row.deviceId()
            );
        }
    }

    private List<DeviceEvaluationRow> loadEvaluationRows(
            String datasetName) {

        String sql = """
                WITH device_labels AS (
                    SELECT
                        device_id,
                        SUM(
                            COALESCE(
                                (extracted_features
                                    -> 'numeric_label_counts'
                                    ->> '0')::BIGINT,
                                0
                            )
                        ) AS normal_flows,
                        SUM(
                            COALESCE(
                                (extracted_features
                                    -> 'numeric_label_counts'
                                    ->> '1')::BIGINT,
                                0
                            )
                        ) AS attack_flows
                    FROM device_observations
                    WHERE source_dataset = ?
                    GROUP BY device_id
                ),
                device_features AS (
                    SELECT
                        device_id,
                        COUNT(*) AS observation_count,
                        COALESCE(
                            AVG(failed_connection_ratio), 0
                        ) AS average_failure_ratio,
                        COALESCE(
                            AVG(packet_rate), 0
                        ) AS average_packet_rate,
                        COALESCE(
                            AVG(destination_entropy), 0
                        ) AS average_destination_entropy
                    FROM device_observations
                    WHERE source_dataset = ?
                    GROUP BY device_id
                ),
                global_packet_stats AS (
                    SELECT
                        COALESCE(
                            AVG(average_packet_rate), 0
                        ) AS global_mean_packet_rate,
                        COALESCE(
                            STDDEV_POP(average_packet_rate), 0
                        ) AS global_packet_rate_stddev,
                        COALESCE(
                            MAX(average_destination_entropy), 0
                        ) AS maximum_destination_entropy
                    FROM device_features
                ),
                packet_percentile AS (
                    SELECT
                        COALESCE(
                            PERCENTILE_CONT(0.95)
                            WITHIN GROUP (ORDER BY packet_rate),
                            0
                        ) AS packet_rate_p95
                    FROM device_observations
                    WHERE source_dataset = ?
                      AND packet_rate IS NOT NULL
                      AND packet_rate >= 0
                ),
                latest_trust AS (
                    SELECT DISTINCT ON (device_id)
                        device_id,
                        trust_score,
                        evidence
                    FROM trust_assessments
                    WHERE trust_score IS NOT NULL
                    ORDER BY device_id, assessed_at DESC, id DESC
                )
                SELECT
                    labels.device_id,
                    labels.normal_flows,
                    labels.attack_flows,
                    trust.trust_score,

                    COALESCE(features.average_failure_ratio, 0)
                        AS average_failure_ratio,

                    COALESCE(features.average_packet_rate, 0)
                        AS average_packet_rate,

                    COALESCE(features.average_destination_entropy, 0)
                        AS average_destination_entropy,

                    COALESCE(stats.global_mean_packet_rate, 0)
                        AS global_mean_packet_rate,

                    COALESCE(stats.global_packet_rate_stddev, 0)
                        AS global_packet_rate_stddev,

                    COALESCE(stats.maximum_destination_entropy, 0)
                        AS maximum_destination_entropy,

                    COALESCE(percentile.packet_rate_p95, 0)
                        AS packet_rate_p95,

                    COALESCE(
                        (trust.evidence ->> 'positiveEvidence')::BIGINT,
                        0
                    ) AS positive_evidence,

                    COALESCE(
                        (trust.evidence ->> 'negativeEvidence')::BIGINT,
                        0
                    ) AS negative_evidence

                FROM device_labels labels

                JOIN latest_trust trust
                    ON trust.device_id = labels.device_id

                JOIN device_features features
                    ON features.device_id = labels.device_id

                CROSS JOIN global_packet_stats stats
                CROSS JOIN packet_percentile percentile

                WHERE labels.normal_flows + labels.attack_flows > 0

                ORDER BY labels.device_id
                """;

        return jdbcTemplate.query(
                sql,
                (result, rowNumber) -> new DeviceEvaluationRow(
                        result.getLong("device_id"),
                        result.getLong("normal_flows"),
                        result.getLong("attack_flows"),
                        result.getDouble("trust_score"),
                        result.getDouble("average_failure_ratio"),
                        result.getDouble("average_packet_rate"),
                        result.getDouble("average_destination_entropy"),
                        result.getDouble("global_mean_packet_rate"),
                        result.getDouble("global_packet_rate_stddev"),
                        result.getDouble("maximum_destination_entropy"),
                        result.getDouble("packet_rate_p95"),
                        result.getLong("positive_evidence"),
                        result.getLong("negative_evidence")
                ),
                datasetName,
                datasetName,
                datasetName
        );
    }

    private void saveModelMetrics(
            Long experimentId,
            String modelName,
            EvaluationMetrics metrics) {

        saveMetric(experimentId, modelName,
                "true_positives", metrics.truePositives());

        saveMetric(experimentId, modelName,
                "true_negatives", metrics.trueNegatives());

        saveMetric(experimentId, modelName,
                "false_positives", metrics.falsePositives());

        saveMetric(experimentId, modelName,
                "false_negatives", metrics.falseNegatives());

        saveMetric(experimentId, modelName,
                "accuracy", metrics.accuracy());

        saveMetric(experimentId, modelName,
                "precision", metrics.precision());

        saveMetric(experimentId, modelName,
                "recall", metrics.recall());

        saveMetric(experimentId, modelName,
                "f1_score", metrics.f1Score());

        saveMetric(experimentId, modelName,
                "false_positive_rate", metrics.falsePositiveRate());

        saveMetric(experimentId, modelName,
                "roc_auc", metrics.rocAuc());

        saveMetric(experimentId, modelName,
                "pr_auc", metrics.prAuc());
    }

    private void saveMetric(
            Long experimentId,
            String modelName,
            String metricName,
            double value) {

        if (!Double.isFinite(value)) {
            return;
        }

        String sql = """
                INSERT INTO evaluation_metrics (
                    experiment_run_id,
                    model_name,
                    metric_name,
                    metric_value,
                    evaluation_split
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        jdbcTemplate.update(
                sql,
                experimentId,
                modelName,
                metricName,
                value,
                "device_level_full_dataset"
        );
    }

    private EvaluationMetricsResponse toResponse(
            EvaluationMetrics metrics) {

        return new EvaluationMetricsResponse(
                metrics.truePositives(),
                metrics.trueNegatives(),
                metrics.falsePositives(),
                metrics.falseNegatives(),
                metrics.accuracy(),
                metrics.precision(),
                metrics.recall(),
                metrics.f1Score(),
                metrics.falsePositiveRate(),
                metrics.rocAuc(),
                metrics.prAuc()
        );
    }

    private double clamp(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }

        return Math.max(0.0, Math.min(1.0, value));
    }

    private record DeviceEvaluationRow(
            Long deviceId,
            long normalFlows,
            long attackFlows,
            double trustScore,
            double averageFailureRatio,
            double averagePacketRate,
            double averageDestinationEntropy,
            double globalMeanPacketRate,
            double globalPacketRateStandardDeviation,
            double maximumDestinationEntropy,
            double packetRateP95,
            long positiveEvidence,
            long negativeEvidence
    ) {}

    public record EvaluationMetricsResponse(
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
            double prAuc
    ) {}

    public record EvaluationRunResult(
            Long experimentRunId,
            String datasetName,
            int evaluatedDevices,
            int attackExposedDevices,
            int normalOnlyDevices,
            double threshold,
            EvaluationMetricsResponse metrics,
            Map<String, EvaluationMetricsResponse> modelComparisons,
            String interpretation
    ) {}
}
