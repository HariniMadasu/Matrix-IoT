
package com.matrixiot.evaluation;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BaselineModelsTest {

    private BaselineModels baselineModels;

    @BeforeEach
    void setUp() {
        baselineModels = new BaselineModels();
    }

    @Test
    void fixedWeightedBaselineCalculatesWeightedScore() {

        Map<String, Double> features = Map.of(
                "failure", 0.8,
                "packet", 0.4,
                "entropy", 0.6
        );

        Map<String, Double> weights = Map.of(
                "failure", 0.55,
                "packet", 0.25,
                "entropy", 0.20
        );

        double result =
                baselineModels.fixedWeightedBaseline(
                        features, weights
                );

        assertEquals(0.66, result, 0.000001);
    }

    @Test
    void fixedWeightedBaselineRejectsMissingFeature() {

        Map<String, Double> features = Map.of(
                "failure", 0.8
        );

        Map<String, Double> weights = Map.of(
                "failure", 0.55,
                "packet", 0.45
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> baselineModels.fixedWeightedBaseline(
                        features, weights
                )
        );
    }

    @Test
    void betaReputationBaselineCalculatesSuspicionScore() {

        double result =
                baselineModels.betaReputationBaseline(
                        8, 2, 1.0, 1.0
                );

        assertEquals(0.25, result, 0.000001);
    }

    @Test
    void betaReputationBaselineReturnsHalfWithNoEvidence() {

        double result =
                baselineModels.betaReputationBaseline(
                        0, 0, 1.0, 1.0
                );

        assertEquals(0.5, result, 0.000001);
    }

    @Test
    void betaReputationBaselineRejectsNegativeEvidence() {

        assertThrows(
                IllegalArgumentException.class,
                () -> baselineModels.betaReputationBaseline(
                        -1, 2, 1.0, 1.0
                )
        );
    }

    @Test
    void zScoreBaselineCalculatesNormalizedAnomalyScore() {

        double result =
                baselineModels.zScoreBaseline(
                        16.0, 10.0, 2.0, 3.0
                );

        assertEquals(1.0, result, 0.000001);
    }

    @Test
    void zScoreBaselineReturnsZeroAtMean() {

        double result =
                baselineModels.zScoreBaseline(
                        10.0, 10.0, 2.0, 3.0
                );

        assertEquals(0.0, result, 0.000001);
    }

    @Test
    void zScoreBaselineHandlesZeroStandardDeviation() {

        double result =
                baselineModels.zScoreBaseline(
                        15.0, 10.0, 0.0, 3.0
                );

        assertEquals(1.0, result, 0.000001);
    }

    @Test
    void zScoreBaselineRejectsInvalidThreshold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> baselineModels.zScoreBaseline(
                        15.0, 10.0, 2.0, 0.0
                )
        );
    }
}
