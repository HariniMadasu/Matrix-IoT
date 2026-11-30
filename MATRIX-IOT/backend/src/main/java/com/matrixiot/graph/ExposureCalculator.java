package com.matrixiot.graph;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ExposureCalculator {

    /**
     * Backward-compatible method:
     * all graph nodes are eligible for scoring.
     */
    public ExposureResult calculate(
            NetworkGraphBuilder.NetworkGraph graph,
            Map<String, Double> trustScores,
            int propagationSteps
    ) {
        return calculate(
                graph,
                trustScores,
                graph == null ? null : graph.getNodes(),
                propagationSteps
        );
    }

    /**
     * Calculates exposure only for eligible device nodes.
     * Endpoint-only nodes remain in the graph but are excluded
     * from individual exposure calculations.
     */
    public ExposureResult calculate(
            NetworkGraphBuilder.NetworkGraph graph,
            Map<String, Double> trustScores,
            Set<String> eligibleNodes,
            int propagationSteps
    ) {

        if (graph == null || trustScores == null || eligibleNodes == null) {
            throw new IllegalArgumentException(
                    "Graph, trust scores and eligible nodes are required."
            );
        }

        if (propagationSteps < 0 || propagationSteps > 20) {
            throw new IllegalArgumentException(
                    "Propagation steps must be between 0 and 20."
            );
        }

        if (!graph.getNodes().containsAll(eligibleNodes)) {
            throw new IllegalArgumentException(
                    "Eligible nodes must belong to the graph."
            );
        }

        Set<String> scoringNodes = new HashSet<>(eligibleNodes);

        Map<String, Double> ownRisk = new HashMap<>();

        for (String node : scoringNodes) {

            Double trust = trustScores.get(node);

            if (trust == null
                    || !Double.isFinite(trust)
                    || trust < 0.0
                    || trust > 100.0) {
                throw new IllegalArgumentException(
                        "Missing or invalid trust score for device: " + node
                );
            }

            ownRisk.put(node, 1.0 - trust / 100.0);
        }

        Map<String, Double> directExposure =
                calculateExposure(graph, ownRisk, scoringNodes);

        Map<String, Double> propagatedExposure =
                new HashMap<>(directExposure);

        for (int step = 0; step < propagationSteps; step++) {

            Map<String, Double> next = new HashMap<>();

            for (String node : scoringNodes) {

                double weightedRisk = 0.0;
                double totalWeight = 0.0;

                for (Map.Entry<String, Double> neighbour
                        : graph.getOutgoingNeighbours(node).entrySet()) {

                    String neighbourId = neighbour.getKey();

                    // Ignore endpoint-only nodes during risk propagation.
                    if (!scoringNodes.contains(neighbourId)) {
                        continue;
                    }

                    double edgeWeight = neighbour.getValue();

                    double neighbourRisk = ownRisk.get(neighbourId);
                    double neighbourExposure =
                            propagatedExposure.get(neighbourId);

                    double combinedRisk =
                            neighbourRisk
                                    + (1.0 - neighbourRisk)
                                    * neighbourExposure;

                    weightedRisk += edgeWeight * combinedRisk;
                    totalWeight += edgeWeight;
                }

                double exposure = totalWeight == 0.0
                        ? 0.0
                        : weightedRisk / totalWeight;

                next.put(node, clamp(exposure));
            }

            propagatedExposure = next;
        }

        Map<String, Double> directPercent = new HashMap<>();
        Map<String, Double> propagatedPercent = new HashMap<>();

        directExposure.forEach((node, value) ->
                directPercent.put(node, value * 100.0));

        propagatedExposure.forEach((node, value) ->
                propagatedPercent.put(node, value * 100.0));

        return new ExposureResult(
                Map.copyOf(directPercent),
                Map.copyOf(propagatedPercent)
        );
    }

    private Map<String, Double> calculateExposure(
            NetworkGraphBuilder.NetworkGraph graph,
            Map<String, Double> ownRisk,
            Set<String> eligibleNodes
    ) {

        Map<String, Double> result = new HashMap<>();

        for (String node : eligibleNodes) {

            double weightedRisk = 0.0;
            double totalWeight = 0.0;

            for (Map.Entry<String, Double> neighbour
                    : graph.getOutgoingNeighbours(node).entrySet()) {

                String neighbourId = neighbour.getKey();

                // Endpoint-only nodes do not contribute individual risk.
                if (!eligibleNodes.contains(neighbourId)) {
                    continue;
                }

                double weight = neighbour.getValue();
                double neighbourRisk = ownRisk.get(neighbourId);

                weightedRisk += weight * neighbourRisk;
                totalWeight += weight;
            }

            double exposure = totalWeight == 0.0
                    ? 0.0
                    : weightedRisk / totalWeight;

            result.put(node, clamp(exposure));
        }

        return result;
    }

    private double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    public record ExposureResult(
            Map<String, Double> directExposure,
            Map<String, Double> propagatedExposure
    ) {}
}