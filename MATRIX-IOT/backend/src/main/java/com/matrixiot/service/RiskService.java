
package com.matrixiot.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.matrixiot.dto.RiskDTO;
import com.matrixiot.graph.CommunicationAnalyzer;
import com.matrixiot.graph.ExposureCalculator;
import com.matrixiot.graph.NetworkGraphBuilder;
import com.matrixiot.model.Device;
import com.matrixiot.model.NetworkEdge;
import com.matrixiot.model.RiskAssessment;
import com.matrixiot.model.TrustAssessment;
import com.matrixiot.repository.DeviceRepository;
import com.matrixiot.repository.NetworkEdgeRepository;
import com.matrixiot.repository.RiskRepository;
import com.matrixiot.repository.TrustRepository;

@Service
public class RiskService {

    private static final double DEFAULT_TRUST_SCORE = 50.0;

    private final DeviceRepository deviceRepository;
    private final NetworkEdgeRepository networkEdgeRepository;
    private final TrustRepository trustRepository;
    private final RiskRepository riskRepository;
    private final ObjectMapper objectMapper;
    private final TrustService trustService;

    private final CommunicationAnalyzer communicationAnalyzer =
            new CommunicationAnalyzer();

    private final NetworkGraphBuilder graphBuilder =
            new NetworkGraphBuilder();

    private final ExposureCalculator exposureCalculator =
            new ExposureCalculator();

    public RiskService(
            DeviceRepository deviceRepository,
            NetworkEdgeRepository networkEdgeRepository,
            TrustRepository trustRepository,
            RiskRepository riskRepository,
            ObjectMapper objectMapper,
            TrustService trustService) {

        this.deviceRepository = deviceRepository;
        this.networkEdgeRepository = networkEdgeRepository;
        this.trustRepository = trustRepository;
        this.riskRepository = riskRepository;
        this.objectMapper = objectMapper;
        this.trustService = trustService;
    }

    /**
     * Generates trust assessments first, then calculates
     * direct and multi-hop network exposure.
     */
    @Transactional
    public List<RiskDTO> analyzeNetwork(int propagationSteps) {

        if (propagationSteps < 0 || propagationSteps > 20) {
            throw new IllegalArgumentException(
                    "Propagation steps must be between 0 and 20."
            );
        }

        List<Device> devices = deviceRepository.findAll();

        if (devices.isEmpty()) {
            throw new IllegalStateException(
                    "No devices are available for network analysis."
            );
        }

        // STEP 1: Generate actual trust assessments.

        List<TrustAssessment> generatedTrustAssessments =
                trustService.assessAllDevicesWithObservations();

        System.out.println(
                "Trust assessments generated: "
                + generatedTrustAssessments.size()
        );

        // STEP 2: Load network edges.

        List<NetworkEdge> storedEdges =
                networkEdgeRepository.findAll();

        Set<String> deviceIds = new HashSet<>();

        Set<String> scorableDeviceIds = new HashSet<>();

        Map<Long, String> externalIds = new HashMap<>();

        for (Device device : devices) {

            String externalId = device.getExternalDeviceId();

            deviceIds.add(externalId);

            if (isScorableDevice(externalId)) {
                scorableDeviceIds.add(externalId);
            }

            externalIds.put(
                    device.getId(),
                    externalId
            );
        }

        // STEP 3: Convert stored edges into communications.

        List<CommunicationAnalyzer.Communication> communications =
                new ArrayList<>();

        for (NetworkEdge edge : storedEdges) {

            String source =
                    externalIds.get(edge.getSourceDeviceId());

            String destination =
                    externalIds.get(edge.getTargetDeviceId());

            if (source == null || destination == null) {
                continue;
            }

            if (source.equals(destination)) {
                continue;
            }

            communications.add(
                    new CommunicationAnalyzer.Communication(
                            source,
                            destination,
                            nonNegative(edge.getByteCount()),
                            nonNegative(edge.getPacketCount()),
                            1L
                    )
            );
        }

        // STEP 4: Calculate communication weights.

        List<CommunicationAnalyzer.WeightedCommunication> weightedEdges =
                communicationAnalyzer.analyze(communications);

        // STEP 5: Build the complete network graph.
        // Endpoint-only nodes and their edges are preserved.

        NetworkGraphBuilder.NetworkGraph graph =
                graphBuilder.build(deviceIds, weightedEdges);

        // STEP 6: Retrieve latest trust assessment per device.

        Map<Long, TrustAssessment> latestTrust =
                new HashMap<>();

        for (TrustAssessment assessment : trustRepository.findAll()) {

            if (assessment.getDevice() == null
                    || assessment.getDevice().getId() == null) {
                continue;
            }

            Long deviceId = assessment.getDevice().getId();

            TrustAssessment existing =
                    latestTrust.get(deviceId);

            if (existing == null) {

                latestTrust.put(deviceId, assessment);

            } else {

                Instant newTime = assessment.getAssessedAt();
                Instant oldTime = existing.getAssessedAt();

                if (newTime != null
                        && (oldTime == null || newTime.isAfter(oldTime))) {

                    latestTrust.put(deviceId, assessment);
                }
            }
        }

        // STEP 7: Prepare trust scores.

        Map<String, Double> trustScores = new HashMap<>();

        Map<String, Boolean> trustAvailability = new HashMap<>();

        for (Device device : devices) {

            TrustAssessment assessment =
                    latestTrust.get(device.getId());

            boolean available =
                    assessment != null
                    && assessment.getTrustScore() != null;

            double trustScore = available
                    ? assessment.getTrustScore()
                    : DEFAULT_TRUST_SCORE;

            String externalId =
                    device.getExternalDeviceId();

            trustScores.put(externalId, trustScore);

            trustAvailability.put(externalId, available);
        }

        // STEP 8: Calculate direct and multi-hop exposure.
        // Only eligible devices receive individual exposure scores.

        ExposureCalculator.ExposureResult exposure =
                exposureCalculator.calculate(
                        graph,
                        trustScores,
                        scorableDeviceIds,
                        propagationSteps
                );

        Map<String, Double> direct =
                exposure.directExposure();

        Map<String, Double> propagated =
                exposure.propagatedExposure();

        // STEP 9: Prepare risk assessments.

        List<RiskAssessment> assessmentsToSave =
                new ArrayList<>();

        List<RiskDTO> responses =
                new ArrayList<>();

        Instant assessedAt = Instant.now();

        for (Device device : devices) {

            String externalId =
                    device.getExternalDeviceId();

            // Skip endpoint-only addresses.
            if (!scorableDeviceIds.contains(externalId)) {
                continue;
            }

            double directScore =
                    direct.getOrDefault(externalId, 0.0);

            double multiHopScore =
                    propagated.getOrDefault(
                            externalId,
                            directScore
                    );

            double finalScore = propagationSteps == 0
                    ? directScore
                    : multiHopScore;

            // Get contributing eligible neighbouring devices.

            List<String> contributors = new ArrayList<>();

            Map<String, Double> outgoingNeighbours =
                    graph.getOutgoingNeighbours(externalId);

            if (outgoingNeighbours != null) {

                for (String neighbourId : outgoingNeighbours.keySet()) {

                    if (scorableDeviceIds.contains(neighbourId)) {
                        contributors.add(neighbourId);
                    }
                }
            }

            // Keep contributor order consistent.

            contributors.sort(String::compareTo);

            // Create database entity.

            RiskAssessment assessment =
                    new RiskAssessment();

            assessment.setDeviceId(device.getId());
            assessment.setAssessedAt(assessedAt);

            assessment.setExposureScore(finalScore);
            assessment.setDirectExposure(directScore);
            assessment.setMultiHopExposure(multiHopScore);

            assessment.setAnalysisDepth(propagationSteps);

            assessment.setContributingDevices(
                    serializeContributors(contributors)
            );

            assessment.setExplanation(
                    buildExplanation(
                            directScore,
                            multiHopScore,
                            trustAvailability.getOrDefault(
                                    externalId,
                                    false
                            ),
                            propagationSteps
                    )
            );

            assessmentsToSave.add(assessment);

            // Prepare API response.

            responses.add(
                    new RiskDTO(
                            device.getId(),
                            externalId,
                            trustScores.get(externalId),
                            trustAvailability.getOrDefault(
                                    externalId,
                                    false
                            ),
                            directScore,
                            multiHopScore,
                            finalScore,
                            propagationSteps,
                            contributors,
                            assessedAt,
                            assessment.getExplanation()
                    )
            );
        }

        // STEP 10: Persist eligible device risk assessments.

        riskRepository.saveAll(assessmentsToSave);

        // STEP 11: Sort highest exposure first.

        responses.sort(
                Comparator.comparing(
                        RiskDTO::exposureScore,
                        Comparator.nullsLast(
                                Comparator.reverseOrder()
                        )
                )
        );

        return responses;
    }

    /**
     * Identifies addresses that represent network endpoints
     * rather than individually scoreable devices.
     *
     * IPv4 and IPv6 link-local addresses remain eligible.
     */
    private boolean isScorableDevice(String externalId) {

        if (externalId == null || externalId.isBlank()) {
            return false;
        }

        String normalized =
                externalId.trim().toLowerCase(Locale.ROOT);

        return !normalized.equals("0.0.0.0")
                && !normalized.endsWith(":0.0.0.0")
                && !normalized.equals("255.255.255.255")
                && !normalized.endsWith(":255.255.255.255");
    }

    /**
     * Returns risk history for a particular device.
     */
    @Transactional(readOnly = true)
    public List<RiskAssessment> getDeviceRiskHistory(Long deviceId) {

        if (deviceId == null || !deviceRepository.existsById(deviceId)) {

            throw new IllegalArgumentException(
                    "Device not found: " + deviceId
            );
        }

        return riskRepository
                .findByDeviceIdOrderByAssessedAtDesc(deviceId);
    }

    /**
     * Returns all saved risk assessments.
     */
    @Transactional(readOnly = true)
    public List<RiskAssessment> getAllRiskAssessments() {

        return riskRepository.findAllByOrderByAssessedAtDesc();
    }

    /**
     * Prevent negative or null network counters.
     */
    private long nonNegative(Long value) {

        if (value == null || value < 0) {
            return 0L;
        }

        return value;
    }

    /**
     * Serialize contributing device IDs into JSON.
     */
    private String serializeContributors(
            List<String> contributors) {

        try {

            return objectMapper.writeValueAsString(
                    contributors
            );

        } catch (JsonProcessingException exception) {

            throw new IllegalStateException(
                    "Could not serialize contributing devices.",
                    exception
            );
        }
    }

    /**
     * Generate an explanation for the exposure result.
     */
    private String buildExplanation(
            double direct,
            double multiHop,
            boolean trustAvailable,
            int depth) {

        String trustNote = trustAvailable
                ? "A calculated device trust assessment was used."
                : "No trust assessment was available; neutral trust of 50 was used.";

        return String.format(
                Locale.ROOT,
                "Direct exposure: %.2f%%. "
                        + "Multi-hop exposure: %.2f%%. "
                        + "Propagation depth: %d. %s "
                        + "Exposure represents network relationship risk, "
                        + "not confirmed device compromise.",
                direct,
                multiHop,
                depth,
                trustNote
        );
    }
}
