package com.matrixiot.graph;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public class GraphMetrics {

    public GraphMetricsResult calculate(
            NetworkGraphBuilder.NetworkGraph graph
    ) {

        if (graph == null) {
            throw new IllegalArgumentException(
                    "Network graph cannot be null."
            );
        }

        Map<String, Integer> degree = new HashMap<>();
        Map<String, Double> weightedDegree = new HashMap<>();

        Map<String, Set<String>> undirected = new HashMap<>();

        for (String node : graph.getNodes()) {
            undirected.put(node, new HashSet<>());
        }

        for (String source : graph.getNodes()) {

            Map<String, Double> neighbours =
                    graph.getOutgoingNeighbours(source);

            double totalWeight = 0.0;
            int totalDegree = 0;

            for (Map.Entry<String, Double> edge : neighbours.entrySet()) {

                String destination = edge.getKey();

                totalDegree++;
                totalWeight += edge.getValue();

                undirected.get(source).add(destination);
                undirected.get(destination).add(source);
            }

            degree.put(source, totalDegree);
            weightedDegree.put(source, totalWeight);
        }

        int components = countComponents(undirected);

        return new GraphMetricsResult(
                Map.copyOf(degree),
                Map.copyOf(weightedDegree),
                components,
                graph.getNodeCount(),
                graph.getEdgeCount()
        );
    }

    private int countComponents(
            Map<String, Set<String>> adjacency
    ) {

        Set<String> visited = new HashSet<>();
        int components = 0;

        for (String node : adjacency.keySet()) {

            if (visited.contains(node)) {
                continue;
            }

            components++;

            Queue<String> queue = new ArrayDeque<>();
            queue.add(node);
            visited.add(node);

            while (!queue.isEmpty()) {

                String current = queue.poll();

                for (String neighbour : adjacency.get(current)) {

                    if (visited.add(neighbour)) {
                        queue.add(neighbour);
                    }
                }
            }
        }

        return components;
    }

    public record GraphMetricsResult(
            Map<String, Integer> degree,
            Map<String, Double> weightedDegree,
            int connectedComponents,
            int nodeCount,
            int edgeCount
    ) {}
}