package com.bookstore.domain.errors;

public final class EntityNotFoundException extends BookStoreException {
    public EntityNotFoundException(String message) {
        super(message);
    }
}
