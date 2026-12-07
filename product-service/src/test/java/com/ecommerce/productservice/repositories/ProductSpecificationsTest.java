package com.ecommerce.productservice.repositories;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProductSpecificationsTest {

    @Test
    void everyWordBecomesARequiredPrefix() {
        assertThat(ProductSpecifications.toBooleanModeQuery("Wireless speak"))
                .isEqualTo("+wireless* +speak*");
    }

    @Test
    void booleanOperatorsTypedByUsersAreRemoved() {
        assertThat(ProductSpecifications.toBooleanModeQuery("-shoes +\"lamp\" (desk)*"))
                .isEqualTo("+shoes* +lamp* +desk*");
    }

    @Test
    void wordsTooShortForTheIndexAreDropped() {
        assertThat(ProductSpecifications.toBooleanModeQuery("tv on wall")).isEqualTo("+wall*");
        assertThat(ProductSpecifications.toBooleanModeQuery("tv")).isNull();
    }
}
