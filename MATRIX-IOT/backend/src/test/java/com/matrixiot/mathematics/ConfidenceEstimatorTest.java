package com.matrixiot.mathematics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class ConfidenceEstimatorTest {

    private final ConfidenceEstimator estimator =
            new ConfidenceEstimator();

    @Test
    void zeroObservationsShouldGiveZeroConfidence() {
        assertEquals(0.0, estimator.calculate(
                0, 0.05, 0.0, 1.0
        ), 0.0001);
    }

    @Test
    void moreObservationsShouldIncreaseConfidence() {
        double low = estimator.calculate(
                10, 0.05, 0.0, 1.0
        );

        double high = estimator.calculate(
                100, 0.05, 0.0, 1.0
        );

        assertTrue(high > low);
    }

    @Test
    void maximumPosteriorVarianceShouldGiveZeroConfidence() {
        assertEquals(0.0, estimator.calculate(
                100, 0.25, 0.0, 1.0
        ), 0.0001);
    }

    @Test
    void completeMissingDataShouldGiveZeroConfidence() {
        assertEquals(0.0, estimator.calculate(
                100, 0.05, 1.0, 1.0
        ), 0.0001);
    }

    @Test
    void zeroBaselineStabilityShouldGiveZeroConfidence() {
        assertEquals(0.0, estimator.calculate(
                100, 0.05, 0.0, 0.0
        ), 0.0001);
    }

    @Test
    void confidenceShouldRemainWithinZeroAndHundred() {
        double result = estimator.calculate(
                1000, 0.01, 0.1, 0.95
        );

        assertTrue(result >= 0.0 && result <= 100.0);
    }

    @Test
    void invalidObservationCountShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> estimator.calculate(
                        -1, 0.05, 0.0, 1.0
                ));
    }

    @Test
    void invalidMissingDataRatioShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> estimator.calculate(
                        100, 0.05, 1.5, 1.0
                ));
    }

    @Test
    void nonFiniteVarianceShouldBeRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> estimator.calculate(
                        100, Double.NaN, 0.0, 1.0
                ));
    }
}