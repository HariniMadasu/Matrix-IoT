package com.matrixiot.mathematics;

public class BayesianReliability {

    public Result calculate(
            long successes,
            long failures,
            double priorAlpha,
            double priorBeta
    ) {

        if (successes < 0 || failures < 0) {
            throw new IllegalArgumentException(
                    "Successes and failures cannot be negative."
            );
        }

        if (priorAlpha <= 0 || priorBeta <= 0) {
            throw new IllegalArgumentException(
                    "Prior parameters must be positive."
            );
        }

        double alpha = priorAlpha + successes;
        double beta = priorBeta + failures;

        double total = alpha + beta;

        double mean = alpha / total;

        double variance =
                (alpha * beta) /
                (total * total * (total + 1.0));

        return new Result(
                alpha,
                beta,
                mean,
                variance,
                successes,
                failures
        );
    }

    public record Result(
            double posteriorAlpha,
            double posteriorBeta,
            double reliability,
            double variance,
            long successes,
            long failures
    ) {
    }
}