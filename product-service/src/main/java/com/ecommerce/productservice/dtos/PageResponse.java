package com.ecommerce.productservice.dtos;

import org.springframework.data.domain.Page;

import java.io.Serializable;
import java.util.List;

/** Stable JSON shape for paged results (Spring's PageImpl JSON is not a stable contract). */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages)
        implements Serializable {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
