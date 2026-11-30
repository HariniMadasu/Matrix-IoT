package com.matrixiot.mathematics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnomalyDetectorTest {

    private final AnomalyDetector detector =
            new AnomalyDetector();

    @Test
    void normalBehaviourShouldNotBeAnomalous() {
        AnomalyDetector.Result result = detector.detect(
                105, 100, 10, 2.5
        );

        assertFalse(result.anomalous());
        assertEquals("NORMAL_RANGE", result.status());
    }

    @Test
    void highDeviationShouldBeDetected() {
        AnomalyDetector.Result result = detector.detect(
                140, 100, 10, 2.5
        );

        assertTrue(result.anomalous());
        assertEquals("UNUSUAL_BEHAVIOUR", result.status());
    }

    @Test
    void lowDeviationShouldAlsoBeDetected() {
        AnomalyDetector.Result result = detector.detect(
                60, 100, 10, 2.5
        );

        assertTrue(result.anomalous());
    }

    @Test
    void zeroDeviationShouldHaveZeroZScore() {
        AnomalyDetector.Result result = detector.detect(
                100, 100, 10, 2.5
        );

        assertEquals(0.0, result.zScore(), 0.0001);
        assertFalse(result.anomalous());
    }

    @Test
    void zeroStandardDeviationAndSameValueShouldBeNormal() {
        AnomalyDetector.Result result = detector.detect(
                100, 100, 0, 2.5
        );

        assertEquals(0.0, result.zScore());
        assertFalse(result.anomalous());
    }

    @Test
    void zeroStandardDeviationAndDifferentValueShouldBeAnomalous() {
        AnomalyDetector.Result result = detector.detect(
                120, 100, 0, 2.5
        );

        assertTrue(result.anomalous());
        assertEquals(
                Double.POSITIVE_INFINITY,
                result.zScore()
        );
    }

    @Test
    void negativeStandardDeviationShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> detector.detect(
                        100, 100, -5, 2.5
                ));
    }

    @Test
    void zeroThresholdShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> detector.detect(
                        100, 100, 10, 0
                ));
    }

    @Test
    void nonFiniteInputShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> detector.detect(
                        Double.NaN, 100, 10, 2.5
                ));
    }
}