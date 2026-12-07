package com.ecommerce.productservice.dtos;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Shape of a product as returned by https://fakestoreapi.com. */
@Getter
@Setter
public class FakeStoreProductDto {
    private Long id;
    private String title;
    private BigDecimal price;
    private String category;
    private String description;
    private String image;
}
