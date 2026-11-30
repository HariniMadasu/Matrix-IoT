package com.matrixiot.mathematics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class TrustFusionEngineTest {

    private final TrustFusionEngine engine =
            new TrustFusionEngine();

    @Test
    void shouldCalculateWeightedTrustScore() {

        TrustFusionEngine.FusionResult result =
                engine.fuse(0.8, 0.7, 0.2);

        double expected =
                (0.55 * 0.8
                + 0.30 * 0.7
                + 0.15 * 0.8) * 100.0;

        assertEquals(expected, result.trustScore(), 0.000001);
    }

    @Test
    void perfectInputsShouldProduceMaximumTrust() {

        TrustFusionEngine.FusionResult result =
                engine.fuse(1.0, 1.0, 0.0);

        assertEquals(100.0, result.trustScore(), 0.000001);
    }

    @Test
    void poorInputsShouldProduceLowTrust() {

        TrustFusionEngine.FusionResult result =
                engine.fuse(0.0, 0.0, 1.0);

        assertEquals(0.0, result.trustScore(), 0.000001);
    }

    @Test
    void shouldRejectInvalidProbability() {

        assertThrows(
                IllegalArgumentException.class,
                () -> engine.fuse(1.5, 0.5, 0.2)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> engine.fuse(0.5, -0.1, 0.2)
        );
    }

    @Test
    void shouldRejectNonFiniteValues() {

        assertThrows(
                IllegalArgumentException.class,
                () -> engine.fuse(Double.NaN, 0.5, 0.2)
        );
    }
}