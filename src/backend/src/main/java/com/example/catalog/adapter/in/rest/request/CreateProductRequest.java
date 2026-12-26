package com.example.catalog.adapter.in.rest.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(name = "CreateProductRequest", description = "Dati per la creazione di un prodotto")
public record CreateProductRequest(

        @Schema(description = "Codice articolo univoco", example = "SKU-0001", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9_-]+$")
        String sku,

        @Schema(description = "Nome del prodotto", example = "Tastiera meccanica", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 200)
        String name,

        @Schema(description = "Descrizione estesa", example = "Layout ITA, switch rossi")
        @Size(max = 2000)
        String description,

        @Schema(description = "Categoria", example = "peripherals", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 100)
        String category,

        @Schema(description = "Prezzo unitario", example = "89.90", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2)
        BigDecimal price,

        @Schema(description = "Quantita' disponibile", example = "25", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull @PositiveOrZero
        Integer stock,

        @Schema(description = "Prodotto vendibile", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        Boolean active) {
}
