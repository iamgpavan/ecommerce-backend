package com.ecommerce.productservice.repositories;

import com.ecommerce.productservice.models.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    @EntityGraph(attributePaths = "category")
    Optional<Product> findWithCategoryById(Long id);

    /** Loads each page's categories in the same query instead of one extra query per category (N+1). */
    @Override
    @EntityGraph(attributePaths = "category")
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "category")
    Page<Product> findAll(Pageable pageable);

    /**
     * Atomically takes stock if (and only if) enough is available. Returns the number of rows
     * updated: 1 on success, 0 when stock is insufficient. Doing the check and the decrement in a
     * single UPDATE avoids the read-modify-write race between concurrent checkouts.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            update Product p
               set p.stockQuantity = p.stockQuantity - :quantity,
                   p.version = p.version + 1
             where p.id = :id and p.stockQuantity >= :quantity
            """)
    int decrementStock(@Param("id") Long id, @Param("quantity") int quantity);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Product p
               set p.stockQuantity = p.stockQuantity + :quantity,
                   p.version = p.version + 1
             where p.id = :id
            """)
    int incrementStock(@Param("id") Long id, @Param("quantity") int quantity);
}
