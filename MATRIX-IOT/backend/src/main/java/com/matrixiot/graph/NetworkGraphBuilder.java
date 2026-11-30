package com.matrixiot.graph;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class NetworkGraphBuilder {

    public NetworkGraph build(
            Set<String> deviceIds,
            java.util.List<CommunicationAnalyzer.WeightedCommunication> edges
    ) {

        if (deviceIds == null || edges == null) {
            throw new IllegalArgumentException(
                    "Device IDs and edges cannot be null."
            );
        }

        Set<String> nodes = new HashSet<>();

        for (String deviceId : deviceIds) {

            if (deviceId == null || deviceId.isBlank()) {
                throw new IllegalArgumentException(
                        "Device IDs cannot be blank."
                );
            }

            nodes.add(deviceId);
        }

        Map<String, Map<String, Double>> adjacency =
                new HashMap<>();

        for (String node : nodes) {
            adjacency.put(node, new HashMap<>());
        }

        for (CommunicationAnalyzer.WeightedCommunication edge : edges) {

            if (edge == null
                    || !nodes.contains(edge.sourceDevice())
                    || !nodes.contains(edge.destinationDevice())) {
                throw new IllegalArgumentException(
                        "Every edge must reference existing graph nodes."
                );
            }

            if (!Double.isFinite(edge.weight())
                    || edge.weight() < 0.0
                    || edge.weight() > 1.0) {
                throw new IllegalArgumentException(
                        "Edge weight must be between 0 and 1."
                );
            }

            adjacency.get(edge.sourceDevice()).merge(
                    edge.destinationDevice(),
                    edge.weight(),
                    Math::max
            );
        }

        return new NetworkGraph(nodes, adjacency);
    }

    public static class NetworkGraph {

        private final Set<String> nodes;
        private final Map<String, Map<String, Double>> adjacency;

        private NetworkGraph(
                Set<String> nodes,
                Map<String, Map<String, Double>> adjacency
        ) {

            this.nodes = Collections.unmodifiableSet(
                    new HashSet<>(nodes)
            );

            Map<String, Map<String, Double>> copy =
                    new HashMap<>();

            adjacency.forEach((node, neighbours) ->
                    copy.put(
                            node,
                            Collections.unmodifiableMap(
                                    new HashMap<>(neighbours)
                            )
                    )
            );

            this.adjacency = Collections.unmodifiableMap(copy);
        }

        public Set<String> getNodes() {
            return nodes;
        }

        public Map<String, Map<String, Double>> getAdjacency() {
            return adjacency;
        }

        public Map<String, Double> getOutgoingNeighbours(String deviceId) {

            return adjacency.getOrDefault(
                    deviceId,
                    Collections.emptyMap()
            );
        }

        public int getNodeCount() {
            return nodes.size();
        }

        public int getEdgeCount() {

            int count = 0;

            for (Map<String, Double> neighbours : adjacency.values()) {
                count += neighbours.size();
            }

            return count;
        }
    }
}