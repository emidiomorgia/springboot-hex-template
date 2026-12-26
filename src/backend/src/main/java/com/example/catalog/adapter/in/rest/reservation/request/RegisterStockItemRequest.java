package com.example.catalog.adapter.in.rest.reservation.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "RegisterStockItemRequest", description = "Giacenza iniziale di uno SKU")
public record RegisterStockItemRequest(

        @Schema(example = "SKU-0001", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9_-]+$")
        String sku,

        @Schema(example = "Tastiera meccanica", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 200)
        String productName,

        @Schema(description = "Giacenza fisica", example = "100", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull @PositiveOrZero
        Integer onHand) {
}
