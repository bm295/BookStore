package com.bookstore.web;

import com.bookstore.application.forecasting.BookSalesRegressor;
import com.bookstore.application.forecasting.BookSalesRegressor.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/books/demand/regression")
public class BookSalesRegressionController {
    private final BookSalesRegressor regressor = new BookSalesRegressor();

    @PostMapping("/train")
    public Model train(@RequestBody List<SalesObservation> samples) {
        return regressor.train(toSamples(samples));
    }

    @PostMapping("/predict")
    public Prediction predict(@RequestBody SalesFeatures features) {
        return new Prediction(regressor.predict(toFeatures(features)));
    }

    @PostMapping("/evaluate")
    public Evaluation evaluate(@RequestBody List<SalesObservation> samples) {
        return regressor.evaluate(toSamples(samples));
    }

    private static List<Sample> toSamples(List<SalesObservation> samples) {
        return samples == null ? null : samples.stream()
                .map(s -> s == null ? null : new Sample(toFeatures(s.features()), count(s.unitsSoldNext30Days())))
                .toList();
    }

    private static Features toFeatures(SalesFeatures features) {
        return features == null ? null : new Features(count(features.unitsSoldLast30Days()));
    }

    // Reject fractional JSON values instead of relying on Jackson's integer coercion.
    private static int count(JsonNode value) {
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()) {
            throw new IllegalArgumentException("Sales counts must be JSON integers within the 32-bit range.");
        }
        return value.intValue();
    }

    public record SalesFeatures(JsonNode unitsSoldLast30Days) {}
    public record SalesObservation(SalesFeatures features, JsonNode unitsSoldNext30Days) {}
    public record Prediction(double predictedUnitsNext30Days) {}
}
