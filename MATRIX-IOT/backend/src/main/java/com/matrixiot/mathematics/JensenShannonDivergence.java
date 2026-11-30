package com.matrixiot.mathematics;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class JensenShannonDivergence {

    public double calculate(
            Map<String, ? extends Number> baseline,
            Map<String, ? extends Number> current
    ) {

        Map<String, Double> p =
                MathematicalUtils.normalize(baseline);

        Map<String, Double> q =
                MathematicalUtils.normalize(current);

        if (p.isEmpty() && q.isEmpty()) {
            return 0.0;
        }

        if (p.isEmpty() || q.isEmpty()) {
            return 1.0;
        }

        Set<String> categories = new HashSet<>();

        categories.addAll(p.keySet());
        categories.addAll(q.keySet());

        double divergence = 0.0;

        for (String category : categories) {

            double pValue = p.getOrDefault(category, 0.0);
            double qValue = q.getOrDefault(category, 0.0);

            double midpoint = (pValue + qValue) / 2.0;

            if (pValue > 0.0) {
                divergence += 0.5 * pValue *
                        log2(pValue / midpoint);
            }

            if (qValue > 0.0) {
                divergence += 0.5 * qValue *
                        log2(qValue / midpoint);
            }
        }

        return MathematicalUtils.clamp(
                divergence, 0.0, 1.0
        );
    }

    private double log2(double value) {
        return Math.log(value) / Math.log(2);
    }
}