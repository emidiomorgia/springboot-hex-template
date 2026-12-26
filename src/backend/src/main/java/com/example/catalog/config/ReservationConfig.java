package com.example.catalog.config;

import com.example.catalog.domain.reservation.ReservationPolicy;
import com.example.catalog.domain.reservation.StockItemRepository;
import com.example.catalog.domain.reservation.StockReservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

/** Registra come bean il domain service, che non ha annotazioni di framework. */
@Configuration(proxyBeanMethods = false)
public class ReservationConfig {

    @Bean
    public ReservationPolicy reservationPolicy(
            StockItemRepository stockItems, StockReservationRepository reservations,
            @Value("${catalog.reservations.max-customer-share}") BigDecimal maxCustomerShare) {
        return new ReservationPolicy(stockItems, reservations, maxCustomerShare);
    }
}
