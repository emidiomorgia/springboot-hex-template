package com.example.catalog.adapter.in.rest.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "ReplaceSupplierRequest", description = "Sostituzione completa (PUT): categorie assenti = nessuna categoria")
public record ReplaceSupplierRequest(

        @Schema(example = "SUP-0001", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 32) @Pattern(regexp = "^[A-Za-z0-9_-]+$")
        String code,

        @Schema(example = "Periferiche Srl", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(max = 200)
        String name,

        @Schema(example = "ordini@periferiche.it", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Email @Size(max = 254)
        String email,

        @Schema(example = "IT", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$")
        String country,

        @Schema(example = "[\"peripherals\"]")
        @Size(max = 20)
        List<@NotBlank @Size(max = 100) String> categories,

        @Schema(example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        Boolean active) {
}
