package com.ecommerce.orderservice.controllers;

import com.ecommerce.orderservice.dtos.AddCartItemRequestDto;
import com.ecommerce.orderservice.dtos.CartDto;
import com.ecommerce.orderservice.dtos.UpdateCartItemRequestDto;
import com.ecommerce.orderservice.services.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartDto getCart(@AuthenticationPrincipal Jwt jwt) {
        return cartService.getCart(CurrentUser.id(jwt));
    }

    @PostMapping("/items")
    public CartDto addItem(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddCartItemRequestDto request) {
        return cartService.addItem(CurrentUser.id(jwt), request.productId(), request.quantity());
    }

    @PutMapping("/items/{productId}")
    public CartDto updateItem(@AuthenticationPrincipal Jwt jwt, @PathVariable("productId") Long productId,
                              @Valid @RequestBody UpdateCartItemRequestDto request) {
        return cartService.updateQuantity(CurrentUser.id(jwt), productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    public CartDto removeItem(@AuthenticationPrincipal Jwt jwt, @PathVariable("productId") Long productId) {
        return cartService.removeItem(CurrentUser.id(jwt), productId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal Jwt jwt) {
        cartService.clear(CurrentUser.id(jwt));
    }
}
