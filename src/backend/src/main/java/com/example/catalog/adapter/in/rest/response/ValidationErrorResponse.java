package com.example.catalog.adapter.in.rest.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "ValidationErrorResponse", description = "Request non valida: un elemento per ogni vincolo violato")
public record ValidationErrorResponse(
        @Schema(example = "Constraint Violation") String title,
        @Schema(example = "400") int status,
        List<Violation> violations) {

    @Schema(name = "Violation")
    public record Violation(
            @Schema(example = "price") String field,
            @Schema(example = "must be greater than or equal to 0.00") String message) {
    }
}
