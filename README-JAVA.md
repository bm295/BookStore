# BookStore Java

Canonical project documentation is in `README.md`. Run `mvn test` to verify the Java implementation.

## Price suggestions

An advisory cubic regression API supports training and book price suggestions using
page count and publication age. See [PRICE_SUGGESTIONS.md](docs/PRICE_SUGGESTIONS.md)
for request examples, storage, validation, and model limitations. Build with Java 25.

## Stock adjustment

`application.commands.AdjustStockUseCase` accepts a book lookup and an inventory repository
through the interfaces in `application.ports`. Call
`execute(bookId, quantityDelta)` to save and return the updated `InventoryItem`.
Use `execute(bookId, quantityDelta, reason)` to supply optional context.
The reason is accepted as input and the inventory file stores the resulting item.
An unknown book or missing inventory item raises `EntityNotFoundException`.
A delta that puts stock outside the supported range raises `DomainValidationException`
before saving.
The returned item exposes `quantityOnHand()` and `isLowStock()`; low stock means
the quantity is at or below its existing reorder threshold. For local file
storage, use `RepositoryBookLookup` with `BookRepository` and
`FileInventoryRepository` pointed at the data directory. Inventory is stored
in `inventory.json` using the schema in `docs/PERSISTENCE_SCHEMA.md`.
