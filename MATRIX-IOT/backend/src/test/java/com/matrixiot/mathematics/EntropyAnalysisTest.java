
package com.matrixiot.mathematics;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class EntropyAnalysisTest {

    private final EntropyCalculator entropyCalculator =
            new EntropyCalculator();

    private final JensenShannonDivergence divergenceCalculator =
            new JensenShannonDivergence();

    @Test
    void testUniformDistributionHasMaximumEntropy() {

        double entropy = entropyCalculator.calculate(
                Map.of("TCP", 10, "UDP", 10, "ICMP", 10)
        );

        assertEquals(1.0, entropy, 1e-9);
    }

    @Test
    void testSingleCategoryHasZeroEntropy() {

        double entropy = entropyCalculator.calculate(
                Map.of("TCP", 100)
        );

        assertEquals(0.0, entropy, 1e-9);
    }

    @Test
    void testEmptyDistributionHasZeroEntropy() {

        double entropy = entropyCalculator.calculate(Map.of());

        assertEquals(0.0, entropy, 1e-9);
    }

    @Test
    void testIdenticalDistributionsHaveZeroDivergence() {

        Map<String, Integer> distribution =
                Map.of("TCP", 70, "UDP", 30);

        double divergence = divergenceCalculator.calculate(
                distribution, distribution
        );

        assertEquals(0.0, divergence, 1e-9);
    }

    @Test
    void testDisjointDistributionsHaveMaximumDivergence() {

        double divergence = divergenceCalculator.calculate(
                Map.of("TCP", 100),
                Map.of("UDP", 100)
        );

        assertEquals(1.0, divergence, 1e-9);
    }

    @Test
    void testDivergenceIsSymmetric() {

        Map<String, Integer> first =
                Map.of("TCP", 80, "UDP", 20);

        Map<String, Integer> second =
                Map.of("TCP", 20, "UDP", 80);

        double forward =
                divergenceCalculator.calculate(first, second);

        double reverse =
                divergenceCalculator.calculate(second, first);

        assertEquals(forward, reverse, 1e-9);
    }

    @Test
    void testNormalizedProbabilitiesSumToOne() {

        Map<String, Double> probabilities =
                MathematicalUtils.normalize(
                        Map.of("TCP", 100, "UDP", 50, "ICMP", 25)
                );

        double sum = probabilities.values()
                .stream()
                .mapToDouble(Double::doubleValue)
                .sum();

        assertEquals(1.0, sum, 1e-9);
    }

    @Test
    void testNegativeDistributionValueIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> MathematicalUtils.normalize(
                        Map.of("TCP", 100, "UDP", -20)
                )
        );
    }

    @Test
    void testInfiniteDistributionValueIsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> MathematicalUtils.normalize(
                        Map.of("TCP", Double.POSITIVE_INFINITY)
                )
        );
    }

    @Test
    void testVeryLargeValuesCanBeNormalized() {

        Map<String, Double> probabilities =
                MathematicalUtils.normalize(
                        Map.of(
                                "TCP", 1.0e308,
                                "UDP", 1.0e308
                        )
                );

        assertEquals(0.5, probabilities.get("TCP"), 1e-9);
        assertEquals(0.5, probabilities.get("UDP"), 1e-9);
    }
}
