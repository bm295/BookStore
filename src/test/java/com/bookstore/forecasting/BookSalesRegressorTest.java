package com.bookstore.forecasting;

import com.bookstore.application.forecasting.BookSalesRegressor;
import com.bookstore.application.forecasting.BookSalesRegressor.*;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookSalesRegressorTest {
    private static final double TOLERANCE = 1e-9;

    private static Sample sample(int previous, int next) {
        return new Sample(new Features(previous), next);
    }

    @Test
    void learnsSlopeAndInterceptFromHistoricalSales() {
        var regressor = new BookSalesRegressor();
        // y = 2x + 1, with x = previous 30-day sales and y = following 30-day sales.
        var model = regressor.train(List.of(sample(6, 13), sample(2, 5), sample(4, 9)));
        assertEquals(2.0, model.slope(), TOLERANCE);
        assertEquals(1.0, model.intercept(), TOLERANCE);
        assertEquals(7.0, regressor.predict(new Features(3)), TOLERANCE);
        assertEquals(1.0, regressor.predict(new Features(0)), TOLERANCE);
    }

    @Test
    void minimizesSquaredLossForNoisyTrainingData() {
        var regressor = new BookSalesRegressor();
        // x = [0, 1, 2], y = [2, 1, 4]. xMean = 1, yMean = 7/3.
        // Centered cross-product = 2, centered x squares = 2.
        var model = regressor.train(List.of(sample(0, 2), sample(1, 1), sample(2, 4)));
        assertEquals(1.0, model.slope(), TOLERANCE);
        assertEquals(4.0 / 3, model.intercept(), TOLERANCE);
        assertEquals(8.0 / 9, regressor.evaluate(List.of(
                sample(0, 2), sample(1, 1), sample(2, 4))).mse(), TOLERANCE);
    }

    @Test
    void evaluatesHeldOutSalesWithoutChangingModel() {
        var regressor = new BookSalesRegressor();
        regressor.train(List.of(sample(2, 5), sample(4, 9), sample(6, 13)));
        // Independent expected predictions: [7, 11], actuals: [8, 9].
        // MAE = (1 + 2)/2 = 1.5; MSE = (1 + 4)/2 = 2.5.
        var result = regressor.evaluate(List.of(sample(3, 8), sample(5, 9)));
        assertEquals(2, result.sampleCount());
        assertEquals(1.5, result.mae(), TOLERANCE);
        assertEquals(2.5, result.mse(), TOLERANCE);
        assertEquals(7.0, regressor.predict(new Features(3)), TOLERANCE);
    }

    @Test
    void clipsNegativeForecastAndEvaluatesTheServedValue() {
        var regressor = new BookSalesRegressor();
        regressor.train(List.of(sample(1, 4), sample(2, 2), sample(3, 0)));
        assertEquals(0.0, regressor.predict(new Features(4)), TOLERANCE);
        var result = regressor.evaluate(List.of(sample(4, 1)));
        assertEquals(1.0, result.mae(), TOLERANCE);
        assertEquals(1.0, result.mse(), TOLERANCE);
    }

    @Test
    void validatesInputsAndPreservesModelAfterFailedTraining() {
        var regressor = new BookSalesRegressor();
        assertThrows(IllegalArgumentException.class, () -> regressor.predict(new Features(0)));
        assertThrows(IllegalArgumentException.class, () -> regressor.evaluate(List.of(sample(0, 0))));
        regressor.train(List.of(sample(0, 0), sample(2, 4)));
        assertThrows(IllegalArgumentException.class, () -> regressor.train(null));
        assertThrows(IllegalArgumentException.class, () -> regressor.train(List.of()));
        assertThrows(IllegalArgumentException.class, () -> regressor.train(List.of(sample(0, 0))));
        assertThrows(IllegalArgumentException.class, () -> regressor.train(List.of(sample(2, 3), sample(2, 5))));
        assertThrows(IllegalArgumentException.class, () -> regressor.train(Arrays.asList(sample(0, 0), null)));
        assertThrows(IllegalArgumentException.class, () -> regressor.evaluate(List.of()));
        assertThrows(IllegalArgumentException.class, () -> regressor.evaluate(null));
        assertThrows(IllegalArgumentException.class, () -> regressor.evaluate(Arrays.asList(sample(0, 0), null)));
        assertThrows(IllegalArgumentException.class, () -> regressor.predict(null));
        assertThrows(IllegalArgumentException.class, () -> new Features(null));
        assertThrows(IllegalArgumentException.class, () -> new Features(-1));
        assertThrows(IllegalArgumentException.class, () -> new Sample(null, 1));
        assertThrows(IllegalArgumentException.class, () -> new Sample(new Features(0), null));
        assertThrows(IllegalArgumentException.class, () -> new Sample(new Features(0), -1));
        assertEquals(2.0, regressor.predict(new Features(1)), TOLERANCE);
    }

    @Test
    void supportsZeroTargetAndLargeSalesCounts() {
        var regressor = new BookSalesRegressor();
        regressor.train(List.of(sample(0, 0), sample(1, 0)));
        assertEquals(0.0, regressor.predict(new Features(2)), TOLERANCE);
        var model = regressor.train(List.of(sample(0, 0), sample(Integer.MAX_VALUE, Integer.MAX_VALUE)));
        assertEquals(1.0, model.slope(), TOLERANCE);
        assertEquals((double) Integer.MAX_VALUE, regressor.predict(new Features(Integer.MAX_VALUE)), TOLERANCE);
    }
}
