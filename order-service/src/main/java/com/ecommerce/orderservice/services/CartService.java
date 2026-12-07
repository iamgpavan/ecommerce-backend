package com.ecommerce.orderservice.services;

import com.ecommerce.orderservice.clients.ProductClient;
import com.ecommerce.orderservice.clients.ProductDto;
import com.ecommerce.orderservice.dtos.CartDto;
import com.ecommerce.orderservice.exceptions.CartItemNotFoundException;
import com.ecommerce.orderservice.models.Cart;
import com.ecommerce.orderservice.models.CartItem;
import com.ecommerce.orderservice.repositories.CartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final ProductClient productClient;

    public CartService(CartRepository cartRepository, ProductClient productClient) {
        this.cartRepository = cartRepository;
        this.productClient = productClient;
    }

    @Transactional(readOnly = true)
    public CartDto getCart(Long userId) {
        return cartRepository.findByUserId(userId).map(this::toDto)
                .orElse(new CartDto(List.of(), BigDecimal.ZERO));
    }

    @Transactional
    public CartDto addItem(Long userId, Long productId, int quantity) {
        productClient.getProduct(productId); // 404 if the product does not exist
        Cart cart = cartRepository.findByUserId(userId).orElseGet(() -> cartRepository.save(new Cart(userId)));
        cart.addItem(productId, quantity);
        return toDto(cart);
    }

    @Transactional
    public CartDto updateQuantity(Long userId, Long productId, int quantity) {
        Cart cart = cartRepository.findByUserId(userId).orElseThrow(() -> new CartItemNotFoundException(productId));
        CartItem item = cart.findItem(productId).orElseThrow(() -> new CartItemNotFoundException(productId));
        item.setQuantity(quantity);
        return toDto(cart);
    }

    @Transactional
    public CartDto removeItem(Long userId, Long productId) {
        Cart cart = cartRepository.findByUserId(userId).orElseThrow(() -> new CartItemNotFoundException(productId));
        cart.removeItem(productId);
        return toDto(cart);
    }

    @Transactional
    public void clear(Long userId) {
        cartRepository.findByUserId(userId).ifPresent(cart -> cart.getItems().clear());
    }

    /** Prices and stock are read live, so the cart always shows what checkout will charge. */
    private CartDto toDto(Cart cart) {
        List<CartDto.Item> items = cart.getItems().stream().map(item -> {
            ProductDto product = productClient.getProduct(item.getProductId());
            BigDecimal lineTotal = product.price().multiply(BigDecimal.valueOf(item.getQuantity()));
            return new CartDto.Item(product.id(), product.title(), product.price(), item.getQuantity(), lineTotal,
                    product.stockQuantity() >= item.getQuantity());
        }).toList();
        BigDecimal subtotal = items.stream().map(CartDto.Item::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartDto(items, subtotal);
    }
}
