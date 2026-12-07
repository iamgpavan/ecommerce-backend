package com.ecommerce.productservice.services;

import com.ecommerce.productservice.dtos.StockRequestDto;
import com.ecommerce.productservice.exceptions.InsufficientStockException;
import com.ecommerce.productservice.exceptions.ProductNotFoundException;
import com.ecommerce.productservice.models.Category;
import com.ecommerce.productservice.models.Product;
import com.ecommerce.productservice.repositories.CategoryRepository;
import com.ecommerce.productservice.repositories.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against an in-memory database to exercise the real UPDATE statements and transaction rollback. */
@SpringBootTest
class InventoryServiceTest {

    @Autowired
    private InventoryService inventoryService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CategoryRepository categoryRepository;

    private Long phoneId;
    private Long caseId;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        Category category = categoryRepository.save(new Category("electronics"));
        phoneId = productRepository.save(product("Phone", category, 5)).getId();
        caseId = productRepository.save(product("Phone case", category, 1)).getId();
    }

    @Test
    void reserveDecrementsStock() {
        inventoryService.reserve(new StockRequestDto(List.of(new StockRequestDto.Item(phoneId, 2))));

        assertThat(stockOf(phoneId)).isEqualTo(3);
    }

    @Test
    void reserveIsAllOrNothing() {
        StockRequestDto request = new StockRequestDto(List.of(
                new StockRequestDto.Item(phoneId, 2),
                new StockRequestDto.Item(caseId, 5)));

        assertThatThrownBy(() -> inventoryService.reserve(request))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(stockOf(phoneId)).isEqualTo(5);
        assertThat(stockOf(caseId)).isEqualTo(1);
    }

    @Test
    void reserveUnknownProductFails() {
        assertThatThrownBy(() -> inventoryService.reserve(
                new StockRequestDto(List.of(new StockRequestDto.Item(-1L, 1)))))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void releaseRestoresStock() {
        inventoryService.reserve(new StockRequestDto(List.of(new StockRequestDto.Item(phoneId, 4))));
        inventoryService.release(new StockRequestDto(List.of(new StockRequestDto.Item(phoneId, 4))));

        assertThat(stockOf(phoneId)).isEqualTo(5);
    }

    private int stockOf(Long id) {
        return productRepository.findById(id).orElseThrow().getStockQuantity();
    }

    private static Product product(String title, Category category, int stock) {
        Product p = new Product();
        p.setTitle(title);
        p.setPrice(new BigDecimal("100.00"));
        p.setCategory(category);
        p.setStockQuantity(stock);
        return p;
    }
}
