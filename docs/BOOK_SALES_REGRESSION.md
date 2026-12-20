# Book sales regression

Practical application of AI strategy task **T2612-19 (Linear Model and Loss)**.
Unlike [demand classification](BOOK_DEMAND_CLASSIFICATION.md), which predicts
FAST_SELLING or SLOW_SELLING, this advisory model predicts a numeric sales count
for a book in the following 30 days. It does not change stock, prices or orders.

## Contract and data

At a historical cutoff date, collect sales for the same book over the previous
30 days (feature x) and the following, non-overlapping 30 days (target y).
Use consistent units, return/cancellation rules and cutoff dates, and only
completed periods. Supply nonnegative JSON integer counts within the signed 32-bit range. A target is never a feature.
Train on older observations and evaluate on later untouched observations; overlapping
windows across the train/evaluation boundary can leak sales and must be avoided.
The caller is responsible for choosing and separating these observations. No
production historical sales dataset or automatic extraction is included.

For this deliberately small model, ordinary least squares fits the raw line
`y_hat = intercept + slope * x` by minimizing training mean squared error (MSE).
The slope is the centered cross-product divided by the centered sum of squared x
deviations, and the intercept is mean(y) - slope * mean(x). The slope represents
the change in predicted future sales per additional previous sale; the intercept
is the raw estimate with zero previous sales. This is an association, not a
causal effect.

Training requires at least two observations with different x values; a successful
fit atomically replaces the model in memory. Invalid training leaves the previous
model unchanged. Prediction and evaluation never retrain. The model is lost when
the process restarts, as with the existing demand classifier. Predictions are
continuous estimates rather than rounded stock counts, and negative raw
predictions are clipped to zero. Evaluation uses the same clipped predictions.

## Run and call

Use Java 25 and Maven: `mvn test`, then `mvn spring-boot:run`.
The APIs below are for the existing local operator application; authentication
is not implemented in this repository.

Train: `POST /api/books/demand/regression/train`

```json
[
  {"features":{"unitsSoldLast30Days":2},"unitsSoldNext30Days":5},
  {"features":{"unitsSoldLast30Days":4},"unitsSoldNext30Days":9},
  {"features":{"unitsSoldLast30Days":6},"unitsSoldNext30Days":13}
]
```

HTTP 200: `{"slope":2.0,"intercept":1.0}`. This small synthetic example
follows the exact line y = 2x + 1.

Predict: `POST /api/books/demand/regression/predict`

```json
{"unitsSoldLast30Days":3}
```

HTTP 200: `{"predictedUnitsNext30Days":7.0}`.

Evaluate: `POST /api/books/demand/regression/evaluate` with held-out actual sales:

```json
[
  {"features":{"unitsSoldLast30Days":3},"unitsSoldNext30Days":8},
  {"features":{"unitsSoldLast30Days":5},"unitsSoldNext30Days":9}
]
```

HTTP 200: `{"sampleCount":2,"mae":1.5,"mse":2.5}`.

| Previous sales | Actual future sales | Prediction | Absolute error | Squared error |
|---:|---:|---:|---:|---:|
| 3 | 8 | 7 | 1 | 1 |
| 5 | 9 | 11 | 2 | 4 |

MAE = (1 + 2)/2 = 1.5 books; MSE = (1 + 4)/2 = 2.5 books squared.
MSE penalizes larger mistakes more strongly; neither metric on this synthetic
example establishes real-world accuracy. Raw training MSE minimizes squared
residuals of the fitted line, while evaluation reports losses for the served,
nonnegative forecast.

Empty/missing/negative observations, insufficient or constant-input training,
and prediction/evaluation before training return HTTP 400. Evaluation requires
at least one valid observation.

## Limitations and verification

This single-feature model omits price, seasonality, promotions, title-specific
behavior and stockouts. Observed sales are not necessarily unconstrained demand;
do not automatically purchase stock based on extrapolated forecasts. Before
operational use, evaluate real later-period data against a simple baseline and
measure errors across relevant books and periods. The synthetic examples and
JUnit checks verify coefficients, nonzero losses, input validation, failed
training, nonnegative output and API behavior; they do not measure live accuracy.
