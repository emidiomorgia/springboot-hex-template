package com.example.catalog.adapter.in.rest.reservation.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ChangeReservationRequest",
        description = "Sostituisce i campi modificabili (PUT); SKU e cliente non cambiano dopo la creazione")
public record ChangeReservationRequest(

        @Schema(example = "15", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull @Positive
        Integer quantity,

        @Schema(description = "Assente o null: la nota viene cancellata")
        @Size(max = 500)
        String note) {
}
