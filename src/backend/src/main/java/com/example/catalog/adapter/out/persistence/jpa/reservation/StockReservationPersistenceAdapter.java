package com.example.catalog.adapter.out.persistence.jpa.reservation;

import com.example.catalog.adapter.out.persistence.jpa.reservation.entity.StockReservationEntity;
import com.example.catalog.adapter.out.persistence.jpa.reservation.mapper.ReservationEntityMapper;
import com.example.catalog.adapter.out.persistence.jpa.reservation.repository.StockReservationJpaRepository;
import com.example.catalog.application.cqs.DomainEventCollector;
import com.example.catalog.domain.reservation.StockReservation;
import com.example.catalog.domain.reservation.StockReservationRepository;
import com.example.catalog.domain.shared.ConcurrentUpdateException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/** Il salvataggio dell'aggregato consegna i suoi domain event al {@link DomainEventCollector}. */
@Repository
@RequiredArgsConstructor
public class StockReservationPersistenceAdapter implements StockReservationRepository {

    private final StockReservationJpaRepository jpaRepository;
    private final ReservationEntityMapper mapper;
    private final DomainEventCollector domainEvents;

    @Override
    public Optional<StockReservation> findById(UUID id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public long sumReservedQuantity(String sku, String customerCode, UUID excludedReservationId) {
        return jpaRepository.sumQuantity(sku, customerCode, excludedReservationId);
    }

    @Override
    public void save(StockReservation reservation) {
        var entity = jpaRepository.findById(reservation.getId()).orElseGet(StockReservationEntity::new);
        mapper.copyToEntity(reservation, entity);
        write(reservation, () -> jpaRepository.saveAndFlush(entity));
    }

    @Override
    public void delete(StockReservation reservation) {
        write(reservation, () -> {
            jpaRepository.findById(reservation.getId()).ifPresent(jpaRepository::delete);
            jpaRepository.flush();
        });
    }

    private void write(StockReservation reservation, Runnable operation) {
        try {
            operation.run();
        } catch (OptimisticLockingFailureException e) {
            throw new ConcurrentUpdateException("Reservation", reservation.getId());
        }
        domainEvents.collectFrom(reservation);
    }
}
