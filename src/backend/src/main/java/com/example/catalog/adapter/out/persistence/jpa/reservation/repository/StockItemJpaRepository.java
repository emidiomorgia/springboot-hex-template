package com.example.catalog.adapter.out.persistence.jpa.reservation.repository;

import com.example.catalog.adapter.out.persistence.jpa.reservation.entity.StockItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockItemJpaRepository extends JpaRepository<StockItemEntity, String> {
}
