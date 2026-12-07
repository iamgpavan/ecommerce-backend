package com.ecommerce.orderservice.controllers;

import com.ecommerce.orderservice.services.OrderService;
import org.springframework.security.oauth2.jwt.Jwt;

final class CurrentUser {

    private CurrentUser() {
    }

    static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    static boolean isAdmin(Jwt jwt) {
        var roles = jwt.getClaimAsStringList("roles");
        return roles != null && roles.contains("ADMIN");
    }

    static OrderService.Customer customer(Jwt jwt) {
        return new OrderService.Customer(id(jwt), jwt.getClaimAsString("email"), jwt.getClaimAsString("name"),
                jwt.getTokenValue());
    }
}
