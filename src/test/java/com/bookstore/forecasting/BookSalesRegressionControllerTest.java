package com.bookstore.forecasting;

import com.bookstore.web.BookSalesRegressionController;
import com.bookstore.web.WebExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BookSalesRegressionControllerTest {
    private static final String BASE = "/api/books/demand/regression";
    private static final String TRAIN = """
            [
              {"features":{"unitsSoldLast30Days":2},"unitsSoldNext30Days":5},
              {"features":{"unitsSoldLast30Days":4},"unitsSoldNext30Days":9},
              {"features":{"unitsSoldLast30Days":6},"unitsSoldNext30Days":13}
            ]
            """;

    @Test
    void trainsPredictsEvaluatesAndRejectsInvalidRequests() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new BookSalesRegressionController())
                .setControllerAdvice(new WebExceptionHandler()).build();
        String features = "{\"unitsSoldLast30Days\":3}";
        mvc.perform(post(BASE + "/predict").contentType(MediaType.APPLICATION_JSON).content(features))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/train").contentType(MediaType.APPLICATION_JSON).content(TRAIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slope").value(2.0))
                .andExpect(jsonPath("$.intercept").value(1.0));
        mvc.perform(post(BASE + "/predict").contentType(MediaType.APPLICATION_JSON).content(features))
                .andExpect(status().isOk()).andExpect(jsonPath("$.predictedUnitsNext30Days").value(7.0));
        mvc.perform(post(BASE + "/evaluate").contentType(MediaType.APPLICATION_JSON).content("""
                [
                  {"features":{"unitsSoldLast30Days":3},"unitsSoldNext30Days":8},
                  {"features":{"unitsSoldLast30Days":5},"unitsSoldNext30Days":9}
                ]
                """)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sampleCount").value(2))
                .andExpect(jsonPath("$.mae").value(1.5))
                .andExpect(jsonPath("$.mse").value(2.5));
        mvc.perform(post(BASE + "/train").contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/predict").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/predict").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitsSoldLast30Days\":-1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/predict").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitsSoldLast30Days\":1.5}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/predict").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitsSoldLast30Days\":2147483648}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/train").contentType(MediaType.APPLICATION_JSON)
                        .content(TRAIN.replace("\"unitsSoldNext30Days\":5", "\"unitsSoldNext30Days\":-0.5")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/evaluate").contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/predict").contentType(MediaType.APPLICATION_JSON).content(features))
                .andExpect(status().isOk()).andExpect(jsonPath("$.predictedUnitsNext30Days").value(7.0));
    }
}
