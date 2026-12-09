
# JPA Entity Relationship Diagram

## RedStack Bazaar - Team Invictus

The application contains seven main JPA entities.

```mermaid
erDiagram

    APP_USER ||--o| VENDOR_PROFILE : owns
    APP_USER ||--o{ CUSTOMER_ORDER : places

    VENDOR_PROFILE ||--o{ PRODUCT : owns

    CUSTOMER_ORDER ||--o{ ORDER_ITEM : contains
    CUSTOMER_ORDER ||--o| INVOICE : generates

    PRODUCT ||--o{ ORDER_ITEM : referenced_by
    PRODUCT ||--o{ SCAN_RECORD : receives

    APP_USER {
        UUID id PK
        String email
        String password
        Roles role
        boolean enabled
    }

    VENDOR_PROFILE {
        UUID id PK
        String businessName
        VendorStatus status
    }

    PRODUCT {
        UUID id PK
        String name
        BigDecimal price
        int stock
        Category category
        Long version
    }

    CUSTOMER_ORDER {
        UUID id PK
        OrderStatus status
        LocalDateTime placedAt
    }

    ORDER_ITEM {
        UUID id PK
        int quantity
    }

    INVOICE {
        UUID id PK
        String invoiceNumber
        String filePath
    }

    SCAN_RECORD {
        UUID id PK
    }
```

## Entity Responsibilities

| Entity | Responsibility |
|---|---|
| AppUser | Stores user identity, authentication and role information |
| VendorProfile | Stores vendor business information and approval status |
| Product | Stores product information, category, price and inventory |
| CustomerOrder | Represents an order placed by a customer |
| OrderItem | Represents an individual product within an order |
| Invoice | Stores invoice information and generated file reference |
| ScanRecord | Stores inventory scanning history |

## Relationships

### AppUser and VendorProfile

A user may own a vendor profile.

### AppUser and CustomerOrder

A customer may place multiple orders.

### VendorProfile and Product

A vendor may own multiple products.

### CustomerOrder and OrderItem

An order contains one or more order items after successful checkout.

### Product and OrderItem

A product may appear in multiple order items.

### CustomerOrder and Invoice

A successfully placed order generates an invoice.

### Product and ScanRecord

A product may have multiple inventory scan records.

## Optimistic Locking

The Product entity uses a version field for optimistic locking.

When multiple transactions attempt to update the same product,
the version is checked before the changes are committed.

A conflicting transaction is rejected instead of allowing
inconsistent inventory quantities.

## Enumerations

- Roles
- Category
- OrderStatus
- VendorStatus
- AuthProvider

## Source

The entity classes are located in:

`../../src/main/java/com/RedStack/Bazaar/models`

This diagram presents the main relationships and selected
attributes rather than every database column.
