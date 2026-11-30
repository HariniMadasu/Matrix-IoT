package com.matrixiot.mathematics;

import java.util.Map;

public class EntropyCalculator {

    public double calculate(Map<String, ? extends Number> distribution) {

        Map<String, Double> probabilities =
                MathematicalUtils.normalize(distribution);

        int categories = probabilities.size();

        if (categories <= 1) {
            return 0.0;
        }

        double entropy = 0.0;

        for (double probability : probabilities.values()) {

            if (probability > 0.0) {
                entropy -= probability *
                        (Math.log(probability) / Math.log(2));
            }
        }

        double maximumEntropy =
                Math.log(categories) / Math.log(2);

        return MathematicalUtils.clamp(
                entropy / maximumEntropy, 0.0, 1.0
        );
    }
}

