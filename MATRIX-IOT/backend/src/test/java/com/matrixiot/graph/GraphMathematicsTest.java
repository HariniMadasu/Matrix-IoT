
package com.matrixiot.graph;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class GraphMathematicsTest {

    @Test
    void shouldBuildCommunicationGraph() {

        CommunicationAnalyzer analyzer =
                new CommunicationAnalyzer();

        var edges = analyzer.analyze(List.of(
                new CommunicationAnalyzer.Communication(
                        "A", "B", 1000, 100, 10
                ),
                new CommunicationAnalyzer.Communication(
                        "A", "B", 500, 50, 5
                )
        ));

        NetworkGraphBuilder builder =
                new NetworkGraphBuilder();

        var graph = builder.build(
                Set.of("A", "B"),
                edges
        );

        assertEquals(2, graph.getNodeCount());
        assertEquals(1, graph.getEdgeCount());

        assertTrue(
                graph.getOutgoingNeighbours("A").containsKey("B")
        );
    }

    @Test
    void shouldCalculateDirectExposure() {

        var edge =
                new CommunicationAnalyzer.WeightedCommunication(
                        "A", "B", 1000, 100, 10, 1.0
                );

        var graph = new NetworkGraphBuilder().build(
                Set.of("A", "B"),
                List.of(edge)
        );

        var result = new ExposureCalculator().calculate(
                graph,
                Map.of(
                        "A", 100.0,
                        "B", 0.0
                ),
                0
        );

        assertEquals(
                100.0,
                result.directExposure().get("A"),
                1e-9
        );

        assertEquals(
                0.0,
                result.directExposure().get("B"),
                1e-9
        );
    }

    @Test
    void shouldCalculateWeightedAverageExposure() {

        var edges = List.of(
                new CommunicationAnalyzer.WeightedCommunication(
                        "A", "B", 100, 10, 1, 0.8
                ),
                new CommunicationAnalyzer.WeightedCommunication(
                        "A", "C", 100, 10, 1, 0.2
                )
        );

        var graph = new NetworkGraphBuilder().build(
                Set.of("A", "B", "C"),
                edges
        );

        var result = new ExposureCalculator().calculate(
                graph,
                Map.of(
                        "A", 100.0,
                        "B", 0.0,
                        "C", 100.0
                ),
                0
        );

        assertEquals(
                80.0,
                result.directExposure().get("A"),
                1e-9
        );
    }

    @Test
    void shouldNotAutomaticallySaturateForManyNeighbours() {

        List<CommunicationAnalyzer.WeightedCommunication> edges =
                new java.util.ArrayList<>();

        Set<String> nodes = new java.util.HashSet<>();
        nodes.add("A");

        Map<String, Double> trust = new java.util.HashMap<>();
        trust.put("A", 100.0);

        for (int i = 0; i < 100; i++) {

            String neighbour = "B" + i;

            nodes.add(neighbour);

            edges.add(
                    new CommunicationAnalyzer.WeightedCommunication(
                            "A", neighbour, 100, 10, 1, 0.3
                    )
            );

            trust.put(neighbour, 80.0);
        }

        var graph = new NetworkGraphBuilder().build(
                nodes,
                edges
        );

        var result = new ExposureCalculator().calculate(
                graph,
                trust,
                0
        );

        assertEquals(
                20.0,
                result.directExposure().get("A"),
                1e-9
        );
    }

    @Test
    void shouldPropagateExposureAcrossMultipleHops() {

        var edges = List.of(
                new CommunicationAnalyzer.WeightedCommunication(
                        "A", "B", 100, 10, 1, 1.0
                ),
                new CommunicationAnalyzer.WeightedCommunication(
                        "B", "C", 100, 10, 1, 1.0
                )
        );

        var graph = new NetworkGraphBuilder().build(
                Set.of("A", "B", "C"),
                edges
        );

        var result = new ExposureCalculator().calculate(
                graph,
                Map.of(
                        "A", 100.0,
                        "B", 100.0,
                        "C", 0.0
                ),
                1
        );

        assertEquals(
                0.0,
                result.directExposure().get("A"),
                1e-9
        );

        assertEquals(
                100.0,
                result.propagatedExposure().get("A"),
                1e-9
        );
    }

    @Test
    void shouldReturnZeroExposureForNodesWithoutOutgoingEdges() {

        var graph = new NetworkGraphBuilder().build(
                Set.of("A", "B"),
                List.of()
        );

        var result = new ExposureCalculator().calculate(
                graph,
                Map.of(
                        "A", 50.0,
                        "B", 20.0
                ),
                2
        );

        assertEquals(
                0.0,
                result.directExposure().get("A"),
                1e-9
        );

        assertEquals(
                0.0,
                result.propagatedExposure().get("B"),
                1e-9
        );
    }

    @Test
    void shouldCalculateGraphMetrics() {

        var edges = List.of(
                new CommunicationAnalyzer.WeightedCommunication(
                        "A", "B", 100, 10, 1, 0.8
                ),
                new CommunicationAnalyzer.WeightedCommunication(
                        "B", "C", 100, 10, 1, 0.5
                )
        );

        var graph = new NetworkGraphBuilder().build(
                Set.of("A", "B", "C", "D"),
                edges
        );

        var result = new GraphMetrics().calculate(graph);

        assertEquals(4, result.nodeCount());
        assertEquals(2, result.edgeCount());
        assertEquals(2, result.connectedComponents());
        assertEquals(1, result.degree().get("A"));
        assertEquals(0, result.degree().get("C"));
    }

    @Test
    void shouldPreserveEndpointNodesButExcludeThemFromExposureScoring() {

        var edges = List.of(
                new CommunicationAnalyzer.WeightedCommunication(
                        "A", "B", 100, 10, 1, 1.0
                ),
                new CommunicationAnalyzer.WeightedCommunication(
                        "A", "255.255.255.255", 100, 10, 1, 1.0
                )
        );

        var graph = new NetworkGraphBuilder().build(
                Set.of("A", "B", "255.255.255.255"),
                edges
        );

        var result = new ExposureCalculator().calculate(
                graph,
                Map.of(
                        "A", 100.0,
                        "B", 0.0
                ),
                Set.of("A", "B"),
                0
        );

        // The complete graph retains the endpoint and both edges.
        assertEquals(3, graph.getNodeCount());
        assertEquals(2, graph.getEdgeCount());

        // Only eligible devices receive exposure results.
        assertEquals(2, result.directExposure().size());

        assertTrue(
                !result.directExposure().containsKey(
                        "255.255.255.255"
                )
        );

        // Broadcast does not influence A's exposure.
        assertEquals(
                100.0,
                result.directExposure().get("A"),
                1e-9
        );
    }

    @Test
    void shouldIgnoreEndpointOnlyConnectionsDuringExposureCalculation() {

        var edge =
                new CommunicationAnalyzer.WeightedCommunication(
                        "A", "0.0.0.0", 100, 10, 1, 1.0
                );

        var graph = new NetworkGraphBuilder().build(
                Set.of("A", "0.0.0.0"),
                List.of(edge)
        );

        var result = new ExposureCalculator().calculate(
                graph,
                Map.of("A", 80.0),
                Set.of("A"),
                0
        );

        assertEquals(2, graph.getNodeCount());
        assertEquals(1, graph.getEdgeCount());

        assertEquals(
                0.0,
                result.directExposure().get("A"),
                1e-9
        );

        assertTrue(
                !result.directExposure().containsKey("0.0.0.0")
        );
    }
}
