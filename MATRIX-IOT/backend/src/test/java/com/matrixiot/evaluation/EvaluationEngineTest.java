package com.matrixiot.evaluation;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class EvaluationEngineTest {

    @Test
    void shouldCalculateClassificationMetrics() {

        MetricsCalculator calculator =
                new MetricsCalculator();

        var result = calculator.calculate(
                List.of(0, 0, 1, 1),
                List.of(0.1, 0.2, 0.8, 0.9),
                0.5
        );

        assertEquals(2, result.truePositives());
        assertEquals(2, result.trueNegatives());
        assertEquals(0, result.falsePositives());
        assertEquals(0, result.falseNegatives());

        assertEquals(1.0, result.accuracy(), 1e-9);
        assertEquals(1.0, result.precision(), 1e-9);
        assertEquals(1.0, result.recall(), 1e-9);
        assertEquals(1.0, result.f1Score(), 1e-9);
        assertEquals(1.0, result.rocAuc(), 1e-9);
    }

    @Test
    void shouldRunFullModelEvaluation() {

        EvaluationEngine engine =
                new EvaluationEngine();

        var samples = List.of(
                new EvaluationEngine.EvaluationSample(
                        0, 0.1,
                        Map.of("anomaly", 0.1),
                        90, 10, 1.0, 1.0, 0.5
                ),
                new EvaluationEngine.EvaluationSample(
                        1, 0.9,
                        Map.of("anomaly", 0.9),
                        10, 90, 5.0, 1.0, 0.5
                )
        );

        var result = engine.evaluate(
                "test-experiment",
                samples,
                0.5,
                5
        );

        assertEquals(2, result.sampleCount());
        assertEquals(
                1.0,
                result.metrics().accuracy(),
                1e-9
        );

        assertNotNull(result.calibration());
    }

    @Test
    void shouldRejectInvalidThreshold() {

        MetricsCalculator calculator =
                new MetricsCalculator();

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        List.of(0, 1),
                        List.of(0.2, 0.8),
                        2.0
                )
        );
    }
}