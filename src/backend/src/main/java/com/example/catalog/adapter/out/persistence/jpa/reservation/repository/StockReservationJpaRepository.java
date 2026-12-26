package com.example.catalog.adapter.out.persistence.jpa.reservation.repository;

import com.example.catalog.adapter.out.persistence.jpa.reservation.entity.StockReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface StockReservationJpaRepository extends JpaRepository<StockReservationEntity, UUID> {

    @Query("""
            select coalesce(sum(r.quantity), 0) from StockReservationEntity r
            where r.sku = :sku and r.customerCode = :customerCode and r.id <> :excludedId
            """)
    long sumQuantity(String sku, String customerCode, UUID excludedId);
}
