package com.matrixiot.mathematics;

public class TrustFusionEngine {

    private static final double BAYESIAN_WEIGHT = 0.55;
    private static final double TEMPORAL_WEIGHT = 0.30;
    private static final double DIVERGENCE_WEIGHT = 0.15;

    public FusionResult fuse(
            double bayesianReliability,
            double temporalReliability,
            double divergence
    ) {
        validateProbability(bayesianReliability);
        validateProbability(temporalReliability);
        validateProbability(divergence);

        double fusedReliability =
                BAYESIAN_WEIGHT * bayesianReliability
                + TEMPORAL_WEIGHT * temporalReliability
                + DIVERGENCE_WEIGHT * (1.0 - divergence);

        double trustScore = MathematicalUtils.clamp(
                fusedReliability * 100.0, 0.0, 100.0
        );

        return new FusionResult(
                trustScore,
                bayesianReliability,
                temporalReliability,
                divergence
        );
    }

    private void validateProbability(double value) {
        if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
            throw new IllegalArgumentException(
                    "Fusion inputs must be finite values between 0 and 1."
            );
        }
    }

    public record FusionResult(
            double trustScore,
            double bayesianReliability,
            double temporalReliability,
            double divergence
    ) {
    }
}