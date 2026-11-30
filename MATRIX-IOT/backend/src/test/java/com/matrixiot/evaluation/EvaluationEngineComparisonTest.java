
package com.matrixiot.evaluation;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.Test;

class EvaluationEngineComparisonTest {

    private final EvaluationEngine evaluationEngine =
            new EvaluationEngine();

    @Test
    void compareBaselinesReturnsMetricsForAllThreeModels() {

        List<EvaluationEngine.EvaluationSample> samples = List.of(

                new EvaluationEngine.EvaluationSample(
                        0, 0.10,
                        Map.of(
                                "failure_ratio", 0.10,
                                "packet_anomaly", 0.20,
                                "destination_entropy", 0.30
                        ),
                        9, 1, 10.0, 10.0, 2.0
                ),

                new EvaluationEngine.EvaluationSample(
                        1, 0.90,
                        Map.of(
                                "failure_ratio", 0.90,
                                "packet_anomaly", 0.80,
                                "destination_entropy", 0.70
                        ),
                        1, 9, 16.0, 10.0, 2.0
                ),

                new EvaluationEngine.EvaluationSample(
                        0, 0.20,
                        Map.of(
                                "failure_ratio", 0.20,
                                "packet_anomaly", 0.10,
                                "destination_entropy", 0.20
                        ),
                        8, 2, 11.0, 10.0, 2.0
                ),

                new EvaluationEngine.EvaluationSample(
                        1, 0.80,
                        Map.of(
                                "failure_ratio", 0.80,
                                "packet_anomaly", 0.90,
                                "destination_entropy", 0.80
                        ),
                        2, 8, 15.0, 10.0, 2.0
                )
        );

        Map<String, Double> weights = Map.of(
                "failure_ratio", 0.55,
                "packet_anomaly", 0.25,
                "destination_entropy", 0.20
        );

        EvaluationEngine.BaselineComparison result =
                evaluationEngine.compareBaselines(
                        samples, weights, 0.5
                );

        assertNotNull(result);
        assertNotNull(result.fixedWeighted());
        assertNotNull(result.betaReputation());
        assertNotNull(result.zScore());
    }
}
