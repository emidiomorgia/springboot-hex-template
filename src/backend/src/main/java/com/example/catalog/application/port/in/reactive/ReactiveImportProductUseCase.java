package com.example.catalog.application.port.in.reactive;

import com.example.catalog.application.command.ImportProductCommand;
import reactor.core.publisher.Mono;

/**
 * Versione reattiva di {@link com.example.catalog.application.port.in.ImportProductUseCase}:
 * il Mono si completa quando il prodotto e' salvato (o scartato perche' lo SKU esiste) e l'evento pubblicato.
 */
public interface ReactiveImportProductUseCase {

    Mono<Void> handle(ImportProductCommand command);
}
