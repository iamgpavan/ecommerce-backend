package com.ecommerce.productservice.services;

import com.ecommerce.productservice.dtos.StockRequestDto;
import com.ecommerce.productservice.exceptions.InsufficientStockException;
import com.ecommerce.productservice.exceptions.ProductNotFoundException;
import com.ecommerce.productservice.repositories.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class InventoryService {

    private final ProductRepository productRepository;

    public InventoryService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Reserves stock for every item or for none (single transaction). Items are processed in
     * product-id order so that two concurrent orders lock rows in the same order and cannot deadlock.
     */
    @Transactional
    public void reserve(StockRequestDto request) {
        for (StockRequestDto.Item item : sorted(request.items())) {
            int updated = productRepository.decrementStock(item.productId(), item.quantity());
            if (updated == 0) {
                if (!productRepository.existsById(item.productId())) {
                    throw new ProductNotFoundException(item.productId());
                }
                throw new InsufficientStockException(item.productId());
            }
        }
    }

    @Transactional
    public void release(StockRequestDto request) {
        for (StockRequestDto.Item item : sorted(request.items())) {
            if (productRepository.incrementStock(item.productId(), item.quantity()) == 0) {
                throw new ProductNotFoundException(item.productId());
            }
        }
    }

    private static List<StockRequestDto.Item> sorted(List<StockRequestDto.Item> items) {
        return items.stream().sorted(Comparator.comparing(StockRequestDto.Item::productId)).toList();
    }
}
