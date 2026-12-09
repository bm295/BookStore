package com.bookstore.application.commands;

import com.bookstore.application.ports.InventoryRepository;
import com.bookstore.domain.errors.DomainValidationException;
import com.bookstore.domain.errors.EntityNotFoundException;
import com.bookstore.domain.inventory.InventoryItem;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AdjustStockUseCaseTest {
    private final Map<Integer, InventoryItem> items = new HashMap<>();
    private final InventoryRepository repository = new InventoryRepository() {
        public Optional<InventoryItem> findByBookId(int bookId) {
            return Optional.ofNullable(items.get(bookId));
        }

        public void save(InventoryItem item) {
            items.put(item.bookId(), item);
        }
    };
    private final AdjustStockUseCase useCase = new AdjustStockUseCase(bookId -> bookId == 1, repository);

    @Test
    void increasingAvailableStockPersistsQuantityAndKeepsItemAboveThreshold() {
        items.put(1, new InventoryItem(1, 8, 5));

        var result = useCase.execute(1, 2);

        assertEquals(new InventoryItem(1, 10, 5), result);
        assertFalse(result.isLowStock());
        assertEquals(result, items.get(1));
    }

    @Test
    void adjustingToThresholdMarksStockLow() {
        items.put(1, new InventoryItem(1, 8, 5));

        var result = useCase.execute(1, -3, "Physical stock count");

        assertEquals(new InventoryItem(1, 5, 5), result);
        assertTrue(result.isLowStock());
        assertEquals(result, items.get(1));
    }

    @Test
    void negativeStockIsRejectedWithoutChangingInventory() {
        var original = new InventoryItem(1, 2, 0);
        items.put(1, original);

        assertThrows(DomainValidationException.class, () -> useCase.execute(1, -3));
        assertEquals(original, items.get(1));
    }

    @Test
    void missingBookIsRejectedEvenWhenInventoryRecordExists() {
        var orphanedItem = new InventoryItem(2, 8, 5);
        items.put(2, orphanedItem);

        assertThrows(EntityNotFoundException.class, () -> useCase.execute(2, 1));
        assertEquals(orphanedItem, items.get(2));
    }

    @Test
    void missingInventoryForExistingBookIsRejected() {
        assertThrows(EntityNotFoundException.class, () -> useCase.execute(1, 1));
        assertTrue(items.isEmpty());
    }
}
