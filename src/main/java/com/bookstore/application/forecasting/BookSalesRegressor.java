package com.bookstore.application.forecasting;

import java.util.List;

/**
 * One-feature, ordinary least squares regression for advisory 30-day sales forecasts.
 * Training learns the raw linear model; served demand is clipped at zero.
 */
public final class BookSalesRegressor {
    public record Features(Integer unitsSoldLast30Days) {
        public Features {
            if (unitsSoldLast30Days == null || unitsSoldLast30Days < 0) {
                throw new IllegalArgumentException("Previous 30-day sales must be present and nonnegative.");
            }
        }
    }

    public record Sample(Features features, Integer unitsSoldNext30Days) {
        public Sample {
            if (features == null || unitsSoldNext30Days == null || unitsSoldNext30Days < 0) {
                throw new IllegalArgumentException("Each sample requires features and nonnegative following 30-day sales.");
            }
        }
    }

    public record Model(double slope, double intercept) {
        public Model {
            if (!Double.isFinite(slope) || !Double.isFinite(intercept)) {
                throw new IllegalArgumentException("Model coefficients must be finite.");
            }
        }

        public double predict(Features features) {
            if (features == null) {
                throw new IllegalArgumentException("Provide previous 30-day sales before predicting.");
            }
            return Math.max(0.0, Math.fma(slope, features.unitsSoldLast30Days(), intercept));
        }
    }

    public record Evaluation(int sampleCount, double mae, double mse) {}

    private volatile Model model;

    /** Replace the current model only after all validation and fitting succeed. */
    public Model train(List<Sample> samples) {
        validateSamples(samples, 2);
        double meanX = samples.stream().mapToInt(s -> s.features().unitsSoldLast30Days()).average().orElseThrow();
        double meanY = samples.stream().mapToInt(Sample::unitsSoldNext30Days).average().orElseThrow();

        // Centered sums avoid the cancellation in sum(x*x) - n * meanX * meanX.
        double crossProduct = 0;
        double squaredDeviation = 0;
        for (Sample sample : samples) {
            double dx = sample.features().unitsSoldLast30Days() - meanX;
            double dy = sample.unitsSoldNext30Days() - meanY;
            crossProduct += dx * dy;
            squaredDeviation += dx * dx;
        }
        if (squaredDeviation == 0) {
            throw new IllegalArgumentException("Training requires at least two distinct previous sales counts.");
        }
        double slope = crossProduct / squaredDeviation;
        Model fitted = new Model(slope, Math.fma(-slope, meanX, meanY));
        model = fitted;
        return fitted;
    }

    public double predict(Features features) {
        return trainedModel().predict(features);
    }

    /** Report MAE and MSE on caller-supplied observations without retraining. */
    public Evaluation evaluate(List<Sample> samples) {
        Model trained = trainedModel();
        validateSamples(samples, 1);
        double sumAbsolute = 0;
        double sumSquared = 0;
        for (Sample sample : samples) {
            double error = trained.predict(sample.features()) - sample.unitsSoldNext30Days();
            sumAbsolute += Math.abs(error);
            sumSquared += error * error;
        }
        return new Evaluation(samples.size(), sumAbsolute / samples.size(), sumSquared / samples.size());
    }

    private Model trainedModel() {
        Model trained = model;
        if (trained == null) {
            throw new IllegalArgumentException("Train a sales regression model before predicting or evaluating.");
        }
        return trained;
    }

    private static void validateSamples(List<Sample> samples, int minimum) {
        if (samples == null || samples.size() < minimum || samples.stream().anyMatch(s -> s == null)) {
            throw new IllegalArgumentException("Provide at least " + minimum + " valid sales observation(s).");
        }
    }
}
