package com.ecommerce.productservice.services;

import com.ecommerce.productservice.events.OrderEvent;
import com.ecommerce.productservice.events.OrderEventHandler;
import com.ecommerce.productservice.models.Category;
import com.ecommerce.productservice.models.Product;
import com.ecommerce.productservice.repositories.CategoryRepository;
import com.ecommerce.productservice.repositories.ProcessedEventRepository;
import com.ecommerce.productservice.repositories.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class OrderEventHandlerTest {

    @Autowired
    private OrderEventHandler handler;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @Test
    void cancelledOrderReleasesStockOnlyOnce() {
        processedEventRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        Category category = categoryRepository.save(new Category("books"));
        Product p = new Product();
        p.setTitle("DDIA");
        p.setPrice(new BigDecimal("1299.00"));
        p.setCategory(category);
        p.setStockQuantity(3);
        Long id = productRepository.save(p).getId();

        OrderEvent event = new OrderEvent("evt-1", "ORDER_CANCELLED", 99L,
                List.of(new OrderEvent.Item(id, 2)), Instant.now());
        handler.handle(event);
        handler.handle(event); // redelivery

        assertThat(productRepository.findById(id).orElseThrow().getStockQuantity()).isEqualTo(5);
    }

    @Test
    void otherEventTypesAreIgnored() {
        handler.handle(new OrderEvent("evt-2", "ORDER_PLACED", 1L, List.of(), Instant.now()));
        assertThat(processedEventRepository.existsById("evt-2")).isFalse();
    }
}
