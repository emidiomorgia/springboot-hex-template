package com.example.catalog.adapter.out.persistence.jpa.reservation;

import com.example.catalog.adapter.out.persistence.jpa.reservation.entity.StockItemEntity;
import com.example.catalog.adapter.out.persistence.jpa.reservation.mapper.ReservationEntityMapper;
import com.example.catalog.adapter.out.persistence.jpa.reservation.repository.StockItemJpaRepository;
import com.example.catalog.application.cqs.DomainEventCollector;
import com.example.catalog.domain.reservation.StockItem;
import com.example.catalog.domain.reservation.StockItemRepository;
import com.example.catalog.domain.reservation.exception.DuplicateStockItemException;
import com.example.catalog.domain.shared.ConcurrentUpdateException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class StockItemPersistenceAdapter implements StockItemRepository {

    private final StockItemJpaRepository jpaRepository;
    private final ReservationEntityMapper mapper;
    private final DomainEventCollector domainEvents;

    @Override
    public Optional<StockItem> findBySku(String sku) {
        return jpaRepository.findById(sku).map(mapper::toDomain);
    }

    /**
     * Nella stessa transazione l'entity e' gia' nella sessione, con la versione letta all'inizio: se nel
     * frattempo un'altra transazione l'ha modificata, il flush fallisce.
     */
    @Override
    public void save(StockItem stockItem) {
        var existing = jpaRepository.findById(stockItem.getSku());
        var entity = existing.orElseGet(StockItemEntity::new);
        mapper.copyToEntity(stockItem, entity);
        try {
            jpaRepository.saveAndFlush(entity);
        } catch (OptimisticLockingFailureException e) {
            throw new ConcurrentUpdateException("Stock item", stockItem.getSku());
        } catch (DataIntegrityViolationException e) {
            // Registrazione concorrente dello stesso SKU, sfuggita al controllo dell'handler
            if (existing.isEmpty()) throw new DuplicateStockItemException(stockItem.getSku());
            throw e;
        }
        domainEvents.collectFrom(stockItem);
    }
}
