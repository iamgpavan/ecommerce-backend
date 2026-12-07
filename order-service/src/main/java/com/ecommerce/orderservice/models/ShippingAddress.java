package com.ecommerce.orderservice.models;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class ShippingAddress {
    @Column(name = "ship_name", nullable = false, length = 100)
    private String name;
    @Column(name = "ship_line1", nullable = false)
    private String line1;
    @Column(name = "ship_line2")
    private String line2;
    @Column(name = "ship_city", nullable = false, length = 100)
    private String city;
    @Column(name = "ship_state", nullable = false, length = 100)
    private String state;
    @Column(name = "ship_postal_code", nullable = false, length = 10)
    private String postalCode;
    @Column(name = "ship_phone", nullable = false, length = 20)
    private String phone;
}
