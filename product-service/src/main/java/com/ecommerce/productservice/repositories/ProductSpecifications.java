package com.ecommerce.productservice.repositories;

import com.ecommerce.productservice.dtos.ProductSearchCriteria;
import com.ecommerce.productservice.models.Product;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public final class ProductSpecifications {

    /** InnoDB ignores FULLTEXT tokens shorter than innodb_ft_min_token_size (3 by default). */
    private static final int MIN_FULLTEXT_TOKEN = 3;

    private ProductSpecifications() {
    }

    public static Specification<Product> matching(ProductSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(criteria.query())) {
                String booleanQuery = toBooleanModeQuery(criteria.query());
                if (booleanQuery != null) {
                    // Uses the FULLTEXT index (see V4 migration).
                    predicates.add(cb.greaterThan(
                            cb.function("match_against", Double.class,
                                    root.get("title"), root.get("description"), cb.literal(booleanQuery)),
                            0.0));
                } else {
                    // Very short terms are not in the FULLTEXT index: fall back to a prefix match on the title.
                    predicates.add(cb.like(cb.lower(root.get("title")), criteria.query().trim().toLowerCase() + "%"));
                }
            }
            if (StringUtils.hasText(criteria.category())) {
                predicates.add(cb.equal(cb.lower(root.get("category").get("name")),
                        criteria.category().trim().toLowerCase()));
            }
            if (criteria.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), criteria.minPrice()));
            }
            if (criteria.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), criteria.maxPrice()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * "wireless speak" -> "+wireless* +speak*": every word required, each as a prefix. Boolean-mode
     * operators typed by the user are stripped so they cannot change the query's meaning.
     * Returns null when no word is long enough for the FULLTEXT index.
     */
    static String toBooleanModeQuery(String text) {
        String terms = Arrays.stream(text.toLowerCase().replaceAll("[^\\p{L}\\p{N}]+", " ").trim().split(" "))
                .filter(word -> word.length() >= MIN_FULLTEXT_TOKEN)
                .map(word -> "+" + word + "*")
                .collect(Collectors.joining(" "));
        return terms.isEmpty() ? null : terms;
    }
}
