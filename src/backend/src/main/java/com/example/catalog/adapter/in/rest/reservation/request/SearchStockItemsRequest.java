package com.example.catalog.adapter.in.rest.reservation.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import io.swagger.v3.oas.annotations.Parameter;

@Getter
@Setter
public class SearchStockItemsRequest {

    @Parameter(description = "Contenuto nello SKU (case-insensitive)", example = "SKU-0001")
    private String sku;

    @Min(0) @Max(1_000_000)
    private int page = 0;

    @Min(1) @Max(100)
    private int size = 20;
}
