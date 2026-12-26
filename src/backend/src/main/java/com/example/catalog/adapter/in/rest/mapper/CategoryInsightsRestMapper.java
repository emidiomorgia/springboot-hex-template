package com.example.catalog.adapter.in.rest.mapper;

import com.example.catalog.adapter.in.rest.response.CategoryInsightsResponse;
import com.example.catalog.application.dto.CategoryInsightsResult;
import com.example.catalog.application.query.GetCategoryInsightsQuery;
import org.mapstruct.Mapper;

/** Contratto HTTP <-> contratto dell'application layer per lo use case Category insights. */
@Mapper
public interface CategoryInsightsRestMapper {

    default GetCategoryInsightsQuery toQuery(String category, int simulations) {
        return new GetCategoryInsightsQuery(category.trim(), simulations);
    }

    CategoryInsightsResponse toResponse(CategoryInsightsResult result);
}
