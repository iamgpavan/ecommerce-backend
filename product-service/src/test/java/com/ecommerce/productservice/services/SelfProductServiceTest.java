package com.ecommerce.productservice.services;

import com.ecommerce.productservice.dtos.ProductRequestDto;
import com.ecommerce.productservice.dtos.ProductResponseDto;
import com.ecommerce.productservice.exceptions.CategoryNotFoundException;
import com.ecommerce.productservice.exceptions.ProductNotFoundException;
import com.ecommerce.productservice.models.Category;
import com.ecommerce.productservice.models.Product;
import com.ecommerce.productservice.repositories.CategoryRepository;
import com.ecommerce.productservice.repositories.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SelfProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @InjectMocks
    private SelfProductService productService;

    private Category books;

    @BeforeEach
    void setUp() {
        books = new Category("books");
        books.setId(2L);
    }

    @Test
    void getProductByIdReturnsDto() {
        Product product = product(10L, "Clean Code", "599.00");
        when(productRepository.findWithCategoryById(10L)).thenReturn(Optional.of(product));

        ProductResponseDto dto = productService.getProductById(10L);

        assertThat(dto.id()).isEqualTo(10L);
        assertThat(dto.title()).isEqualTo("Clean Code");
        assertThat(dto.category()).isEqualTo("books");
    }

    @Test
    void getProductByIdThrowsWhenMissing() {
        when(productRepository.findWithCategoryById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getProductById(99L))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void createProductResolvesCategoryByName() {
        when(categoryRepository.findByNameIgnoreCase("Books")).thenReturn(Optional.of(books));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        ProductResponseDto dto = productService.createProduct(
                new ProductRequestDto("DDIA", "Kleppmann", new BigDecimal("1299.00"), null, "Books", 5));

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.category()).isEqualTo("books");
        assertThat(dto.stockQuantity()).isEqualTo(5);
    }

    @Test
    void createProductFailsForUnknownCategory() {
        when(categoryRepository.findByNameIgnoreCase("toys")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.createProduct(
                new ProductRequestDto("Lego", null, BigDecimal.TEN, null, "toys", 1)))
                .isInstanceOf(CategoryNotFoundException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void deleteProductThrowsWhenMissing() {
        when(productRepository.existsById(5L)).thenReturn(false);

        assertThatThrownBy(() -> productService.deleteProduct(5L))
                .isInstanceOf(ProductNotFoundException.class);
        verify(productRepository, never()).deleteById(any());
    }

    private Product product(Long id, String title, String price) {
        Product p = new Product();
        p.setId(id);
        p.setTitle(title);
        p.setPrice(new BigDecimal(price));
        p.setCategory(books);
        p.setStockQuantity(3);
        return p;
    }
}
