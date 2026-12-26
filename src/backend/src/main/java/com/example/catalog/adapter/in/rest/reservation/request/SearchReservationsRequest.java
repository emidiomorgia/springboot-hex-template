package com.example.catalog.adapter.in.rest.reservation.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import io.swagger.v3.oas.annotations.Parameter;

@Getter
@Setter
public class SearchReservationsRequest {

    @Parameter(description = "Contenuto nello SKU (case-insensitive)", example = "SKU-0001")
    private String sku;

    @Parameter(description = "Contenuto nel codice cliente (case-insensitive)", example = "CUST-01")
    private String customerCode;

    @Min(0) @Max(1_000_000)
    private int page = 0;

    @Min(1) @Max(100)
    private int size = 20;

    @Pattern(regexp = "createdAt|sku|customerCode|quantity")
    private String sort = "createdAt";

    @Pattern(regexp = "(?i)asc|desc")
    private String direction = "desc";
}
