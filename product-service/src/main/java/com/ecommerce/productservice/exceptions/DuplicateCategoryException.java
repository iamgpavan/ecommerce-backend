package com.ecommerce.productservice.exceptions;

public class DuplicateCategoryException extends RuntimeException {
    public DuplicateCategoryException(String name) {
        super("Category already exists: " + name);
    }
}
