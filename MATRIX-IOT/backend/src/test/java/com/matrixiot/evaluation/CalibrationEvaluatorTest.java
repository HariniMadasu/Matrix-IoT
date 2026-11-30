package com.matrixiot.evaluation;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class CalibrationEvaluatorTest {

    private final CalibrationEvaluator evaluator =
            new CalibrationEvaluator();

    @Test
    void shouldCalculateBrierScore() {

        var result = evaluator.evaluate(
                List.of(0.1, 0.9),
                List.of(0, 1),
                5
        );

        assertEquals(0.01, result.brierScore(), 1e-9);
    }

    @Test
    void shouldIdentifyPerfectCalibrationForSimpleExample() {

        var result = evaluator.evaluate(
                List.of(0.0, 1.0),
                List.of(0, 1),
                5
        );

        assertEquals(0.0, result.brierScore(), 1e-9);
        assertEquals(0.0, result.expectedCalibrationError(), 1e-9);
    }

    @Test
    void shouldRejectInvalidProbabilities() {

        assertThrows(
                IllegalArgumentException.class,
                () -> evaluator.evaluate(
                        List.of(1.5),
                        List.of(1),
                        5
                )
        );
    }

    @Test
    void plattCalibratorShouldProduceValidProbabilities() {

        ProbabilityCalibrator calibrator =
                new ProbabilityCalibrator();

        calibrator.fit(
                List.of(-2.0, -1.0, 1.0, 2.0),
                List.of(0, 0, 1, 1)
        );

        double probability = calibrator.calibrate(1.5);

        assertTrue(probability >= 0.0);
        assertTrue(probability <= 1.0);
        assertTrue(calibrator.isFitted());
    }
}