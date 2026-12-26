package com.example.catalog.adapter.out.persistence.mongo.document;

import lombok.Getter;
import lombok.Setter;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Documento MongoDB della collection {@code supplier}: dettaglio dell'adapter,
 * invisibile al core (equivalente di ProductEntity lato JPA).
 * <p>
 * Le categorie sono un array nel documento: nessuna tabella di join.
 */
@Document(collection = "supplier")
@Getter
@Setter
public class SupplierDocument {

    @Id
    private ObjectId id;
    private String code;
    private String name;
    private String email;
    private String country;
    private List<String> categories = new ArrayList<>();
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;
}
