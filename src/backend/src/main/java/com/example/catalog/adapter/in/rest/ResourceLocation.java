package com.example.catalog.adapter.in.rest;

import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/** Header Location di una risorsa appena creata: URI della richiesta seguito dall'id. */
public final class ResourceLocation {

    private ResourceLocation() {
    }

    public static URI of(ServerHttpRequest request, Object id) {
        return UriComponentsBuilder.fromUri(request.getURI())
                .replaceQuery(null)
                .path("/{id}")
                .build(id);
    }
}
