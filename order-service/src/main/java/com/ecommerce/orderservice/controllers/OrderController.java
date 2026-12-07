package com.ecommerce.orderservice.controllers;

import com.ecommerce.orderservice.dtos.CheckoutRequestDto;
import com.ecommerce.orderservice.dtos.OrderDto;
import com.ecommerce.orderservice.dtos.PageResponse;
import com.ecommerce.orderservice.services.OrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto checkout(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CheckoutRequestDto request) {
        return orderService.checkout(CurrentUser.customer(jwt), request.shippingAddress());
    }

    @GetMapping
    public PageResponse<OrderDto> myOrders(@AuthenticationPrincipal Jwt jwt,
                                           @PageableDefault(size = 10) Pageable pageable) {
        return orderService.getOrders(CurrentUser.id(jwt), pageable);
    }

    @GetMapping("/{id}")
    public OrderDto getOrder(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        return orderService.getOrder(id, CurrentUser.id(jwt), CurrentUser.isAdmin(jwt));
    }

    @PostMapping("/{id}/cancel")
    public OrderDto cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        return orderService.cancelByCustomer(id, CurrentUser.id(jwt), CurrentUser.isAdmin(jwt));
    }
}
