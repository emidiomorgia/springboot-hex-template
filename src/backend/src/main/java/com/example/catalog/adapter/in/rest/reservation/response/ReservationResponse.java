package com.example.catalog.adapter.in.rest.reservation.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(name = "ReservationResponse", description = "Prenotazione di stock")
public record ReservationResponse(UUID id, String sku, String productName, String customerCode, int quantity,
                                  String note, Instant createdAt, Instant updatedAt) {
}
