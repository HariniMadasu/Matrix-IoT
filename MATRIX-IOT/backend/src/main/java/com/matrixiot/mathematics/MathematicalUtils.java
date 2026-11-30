
package com.matrixiot.mathematics;

import java.util.LinkedHashMap;
import java.util.Map;

public final class MathematicalUtils {

    private MathematicalUtils() {
    }

    public static double clamp(
            double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    public static double safeDivide(
            double numerator, double denominator) {
        if (denominator == 0.0) {
            return 0.0;
        }
        return numerator / denominator;
    }

    public static double mean(double[] values) {
        if (values == null || values.length == 0) {
            return 0.0;
        }

        double sum = 0.0;
        for (double value : values) {
            sum += value;
        }

        return sum / values.length;
    }

    public static double variance(double[] values) {
        if (values == null || values.length < 2) {
            return 0.0;
        }

        double average = mean(values);
        double sum = 0.0;

        for (double value : values) {
            double difference = value - average;
            sum += difference * difference;
        }

        return sum / values.length;
    }

    public static double standardDeviation(double[] values) {
        return Math.sqrt(variance(values));
    }

    public static Map<String, Double> normalize(
            Map<String, ? extends Number> values) {

        Map<String, Double> result = new LinkedHashMap<>();

        if (values == null || values.isEmpty()) {
            return result;
        }

        double maximum = 0.0;

        for (Map.Entry<String, ? extends Number> entry
                : values.entrySet()) {

            Number number = entry.getValue();

            if (number == null) {
                continue;
            }

            double value = number.doubleValue();

            if (!Double.isFinite(value) || value < 0.0) {
                throw new IllegalArgumentException(
                        "Distribution values must be finite and non-negative."
                );
            }

            maximum = Math.max(maximum, value);
        }

        if (maximum == 0.0) {
            return result;
        }

        double scaledTotal = 0.0;

        for (Number number : values.values()) {
            if (number != null) {
                scaledTotal += number.doubleValue() / maximum;
            }
        }

        if (scaledTotal == 0.0) {
            return result;
        }

        for (Map.Entry<String, ? extends Number> entry
                : values.entrySet()) {

            Number number = entry.getValue();

            if (number != null && number.doubleValue() > 0.0) {
                double probability =
                        (number.doubleValue() / maximum) / scaledTotal;

                result.put(entry.getKey(), probability);
            }
        }

        return result;
    }
}
