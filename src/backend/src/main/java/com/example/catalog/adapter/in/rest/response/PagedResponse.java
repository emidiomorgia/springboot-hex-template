package com.example.catalog.adapter.in.rest.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "PagedResponse", description = "Pagina di risultati")
public record PagedResponse<T>(
        List<T> items,
        @Schema(example = "0") int page,
        @Schema(example = "20") int size,
        @Schema(example = "57") long totalElements,
        @Schema(example = "3") int totalPages) {
}
