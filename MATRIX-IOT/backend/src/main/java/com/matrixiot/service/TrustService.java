
package com.matrixiot.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.matrixiot.mathematics.AnomalyDetector;
import com.matrixiot.mathematics.BayesianReliability;
import com.matrixiot.mathematics.ConfidenceEstimator;
import com.matrixiot.mathematics.JensenShannonDivergence;
import com.matrixiot.mathematics.MathematicalUtils;
import com.matrixiot.mathematics.TemporalAnalyzer;
import com.matrixiot.mathematics.TrustFusionEngine;
import com.matrixiot.model.Device;
import com.matrixiot.model.DeviceObservation;
import com.matrixiot.model.TrustAssessment;
import com.matrixiot.repository.DeviceRepository;
import com.matrixiot.repository.ObservationRepository;
import com.matrixiot.repository.TrustRepository;

import jakarta.transaction.Transactional;

@Service
public class TrustService {

    private static final double PRIOR_ALPHA = 2.0;
    private static final double PRIOR_BETA = 2.0;

    private static final double EWMA_LAMBDA = 0.70;

    private static final double FAILURE_WEIGHT = 0.55;
    private static final double PACKET_WEIGHT = 0.25;
    private static final double DIVERGENCE_WEIGHT = 0.20;

    private final DeviceRepository deviceRepository;
    private final ObservationRepository observationRepository;
    private final TrustRepository trustRepository;

    private final BayesianReliability bayesianReliability;
    private final TemporalAnalyzer temporalAnalyzer;
    private final JensenShannonDivergence divergenceCalculator;
    private final ConfidenceEstimator confidenceEstimator;
    private final AnomalyDetector anomalyDetector;
    private final TrustFusionEngine trustFusionEngine;

    public TrustService(
            DeviceRepository deviceRepository,
            ObservationRepository observationRepository,
            TrustRepository trustRepository) {

        this.deviceRepository = deviceRepository;
        this.observationRepository = observationRepository;
        this.trustRepository = trustRepository;

        this.bayesianReliability = new BayesianReliability();
        this.temporalAnalyzer = new TemporalAnalyzer();
        this.divergenceCalculator = new JensenShannonDivergence();
        this.confidenceEstimator = new ConfidenceEstimator();
        this.anomalyDetector = new AnomalyDetector();
        this.trustFusionEngine = new TrustFusionEngine();
    }

    /**
     * Calculates and persists trust for one device.
     */
    @Transactional
    public TrustAssessment assessDevice(Long deviceId) {

        if (deviceId == null || deviceId <= 0) {
            throw new IllegalArgumentException(
                    "A valid device ID is required."
            );
        }

        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Device not found: " + deviceId
                ));

        List<DeviceObservation> observations =
                observationRepository
                        .findByDeviceIdOrderByWindowStartAsc(deviceId);

        if (observations == null || observations.isEmpty()) {
            throw new IllegalStateException(
                    "No observations available for device: " + deviceId
            );
        }

        int observationCount = observations.size();

        double packetRateP95 =
                calculatePacketRateP95(observations);

        List<Double> behaviourScores = new ArrayList<>();
        List<Double> divergenceValues = new ArrayList<>();

        Map<String, Double> previousProtocolDistribution = Map.of();

        long missingValueCount = 0;

        // STEP 1: Calculate behavioural scores.

        for (DeviceObservation observation : observations) {

            Double failedRatioValue =
                    observation.getFailedConnectionRatio();

            Double packetRateValue =
                    observation.getPacketRate();

            double failedRatio =
                    failedRatioValue == null
                            ? Double.NaN
                            : failedRatioValue;

            double packetRate =
                    packetRateValue == null
                            ? Double.NaN
                            : packetRateValue;

            Map<String, Double> currentProtocolDistribution =
                    toNumericDistribution(
                            observation.getProtocolDistribution()
                    );

            if (!Double.isFinite(failedRatio)
                    || failedRatio < 0.0
                    || failedRatio > 1.0) {
                missingValueCount++;
            }

            if (!Double.isFinite(packetRate) || packetRate < 0.0) {
                missingValueCount++;
            }

            if (currentProtocolDistribution.isEmpty()) {
                missingValueCount++;
            }

            // STEP 2: Failure penalty.

            double failurePenalty;

            if (!Double.isFinite(failedRatio)
                    || failedRatio < 0.0
                    || failedRatio > 1.0) {

                failurePenalty = 0.5;

            } else {

                failurePenalty = failedRatio;
            }

            // STEP 3: Packet-rate penalty.

            double packetPenalty;

            if (!Double.isFinite(packetRate) || packetRate < 0.0) {

                packetPenalty = 0.5;

            } else if (packetRateP95 <= 0.0) {

                packetPenalty = packetRate > 0.0 ? 1.0 : 0.0;

            } else if (packetRate > packetRateP95) {

                packetPenalty = 1.0;

            } else {

                packetPenalty =
                        0.25 * packetRate / packetRateP95;
            }

            // STEP 4: Protocol divergence.

            double divergence = 0.0;

            if (!currentProtocolDistribution.isEmpty()
                    && !previousProtocolDistribution.isEmpty()) {

                divergence = divergenceCalculator.calculate(
                        previousProtocolDistribution,
                        currentProtocolDistribution
                );
            }

            if (!currentProtocolDistribution.isEmpty()) {
                previousProtocolDistribution =
                        currentProtocolDistribution;
            }

            // STEP 5: Behaviour score.

            double totalPenalty =
                    FAILURE_WEIGHT * failurePenalty
                    + PACKET_WEIGHT * packetPenalty
                    + DIVERGENCE_WEIGHT * divergence;

            double behaviourScore =
                    MathematicalUtils.clamp(
                            1.0 - totalPenalty,
                            0.0,
                            1.0
                    );

            behaviourScores.add(behaviourScore);
            divergenceValues.add(divergence);
        }

        // STEP 6: Bayesian reliability.

        long positiveEvidence = behaviourScores.stream()
                .filter(score -> score >= 0.5)
                .count();

        long negativeEvidence =
                observationCount - positiveEvidence;

        BayesianReliability.Result bayesianResult =
                bayesianReliability.calculate(
                        positiveEvidence,
                        negativeEvidence,
                        PRIOR_ALPHA,
                        PRIOR_BETA
                );

        double bayesianScore =
                bayesianResult.reliability();

        // STEP 7: Temporal reliability using EWMA.

        List<Double> temporalScores =
                temporalAnalyzer.calculateEWMA(
                        behaviourScores,
                        EWMA_LAMBDA
                );

        double temporalScore =
                temporalScores.get(temporalScores.size() - 1);

        // STEP 8: Average protocol divergence.

        double averageDivergence =
                divergenceValues.stream()
                        .mapToDouble(Double::doubleValue)
                        .average()
                        .orElse(0.0);

        // STEP 9: Trust fusion.

        TrustFusionEngine.FusionResult fusionResult =
                trustFusionEngine.fuse(
                        bayesianScore,
                        temporalScore,
                        averageDivergence
                );

        double trustScore = fusionResult.trustScore();

        // STEP 10: Confidence estimation.

        double[] behaviourArray = behaviourScores.stream()
                .mapToDouble(Double::doubleValue)
                .toArray();

        double baselineStability =
                MathematicalUtils.clamp(
                        1.0 - MathematicalUtils.standardDeviation(
                                behaviourArray
                        ),
                        0.0,
                        1.0
                );

        double missingDataRatio =
                (double) missingValueCount
                / (observationCount * 3.0);

        double confidencePercentage =
                confidenceEstimator.calculate(
                        observationCount,
                        bayesianResult.variance(),
                        missingDataRatio,
                        baselineStability
                );

        double confidence =
                MathematicalUtils.clamp(
                        confidencePercentage / 100.0,
                        0.0,
                        1.0
                );

        // STEP 11: Anomaly detection.

        double meanBehaviour =
                MathematicalUtils.mean(behaviourArray);

        double standardDeviation =
                MathematicalUtils.standardDeviation(behaviourArray);

        double latestBehaviourScore =
                behaviourScores.get(behaviourScores.size() - 1);

        AnomalyDetector.Result anomalyResult =
                anomalyDetector.detect(
                        latestBehaviourScore,
                        meanBehaviour,
                        standardDeviation,
                        2.5
                );

        boolean anomalyDetected =
                anomalyResult.anomalous();

        double zScore = anomalyResult.zScore();

        double anomalyScore;

        if (!Double.isFinite(zScore)) {

            anomalyScore = 1.0;

        } else {

            anomalyScore =
                    MathematicalUtils.clamp(
                            Math.abs(zScore) / 6.0,
                            0.0,
                            1.0
                    );
        }

        // STEP 12: Prepare evidence.

        Map<String, Object> evidence = new HashMap<>();

        evidence.put("observationCount", observationCount);
        evidence.put("positiveEvidence", positiveEvidence);
        evidence.put("negativeEvidence", negativeEvidence);

        evidence.put("bayesianReliability", bayesianScore);
        evidence.put("temporalReliability", temporalScore);

        evidence.put("averageProtocolDivergence", averageDivergence);
        evidence.put("latestBehaviourScore", latestBehaviourScore);

        evidence.put("missingValueCount", missingValueCount);
        evidence.put("packetRateP95", packetRateP95);

        evidence.put("posteriorVariance", bayesianResult.variance());
        evidence.put("anomalyDetected", anomalyDetected);
        evidence.put("anomalyStatus", anomalyResult.status());

        // STEP 13: Create and persist assessment.

        TrustAssessment assessment = new TrustAssessment();

        assessment.setDevice(device);
        assessment.setTrustScore(trustScore);
        assessment.setConfidence(confidence);
        assessment.setReliability(bayesianScore);
        assessment.setAnomalyScore(anomalyScore);

        /*
         * Provisional proxy:
         * Bayesian behavioural reliability is not yet a separately
         * calibrated probability of normal behaviour.
         */
        assessment.setPosteriorNormalProbability(bayesianScore);

        assessment.setEvidence(evidence);

        assessment.setExplanation(
                "Trust assessment calculated from "
                + observationCount
                + " behavioural observation windows using "
                + "Bayesian reliability, temporal EWMA, "
                + "protocol divergence and confidence estimation. "
                + "Dataset attack labels were excluded from scoring. "
                + "Anomaly detected: "
                + anomalyDetected
                + "."
        );

        return trustRepository.save(assessment);
    }

    /**
     * Calculates trust for every device having observations.
     * Devices without observations are skipped.
     */
    @Transactional
    public List<TrustAssessment> assessAllDevicesWithObservations() {

        List<TrustAssessment> assessments = new ArrayList<>();

        List<Device> devices = deviceRepository.findAll();

        for (Device device : devices) {

            List<DeviceObservation> observations =
                    observationRepository
                            .findByDeviceIdOrderByWindowStartAsc(
                                    device.getId()
                            );

            if (observations != null && !observations.isEmpty()) {

                TrustAssessment assessment =
                        assessDevice(device.getId());

                assessments.add(assessment);
            }
        }

        return assessments;
    }

    // Calculate the 95th percentile of valid packet rates.

    private double calculatePacketRateP95(
            List<DeviceObservation> observations) {

        List<Double> values = observations.stream()
                .map(DeviceObservation::getPacketRate)
                .filter(value ->
                        value != null
                        && Double.isFinite(value)
                        && value >= 0.0
                )
                .sorted(Comparator.naturalOrder())
                .toList();

        if (values.isEmpty()) {
            return 0.0;
        }

        int index =
                (int) Math.ceil(values.size() * 0.95) - 1;

        index = Math.max(
                0,
                Math.min(index, values.size() - 1)
        );

        return values.get(index);
    }

    // Convert protocol counts into a numeric distribution.

    private Map<String, Double> toNumericDistribution(
            Map<String, Object> distribution) {

        Map<String, Double> result = new HashMap<>();

        if (distribution == null || distribution.isEmpty()) {
            return result;
        }

        distribution.forEach((key, value) -> {

            if (key == null || value == null) {
                return;
            }

            if (value instanceof Number number) {

                double numericValue = number.doubleValue();

                if (Double.isFinite(numericValue)
                        && numericValue >= 0.0) {

                    result.put(key, numericValue);
                }
            }
        });

        return result;
    }
}
