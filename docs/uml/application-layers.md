
# Application Architecture and Layers

## RedStack Bazaar - Team Invictus

The application follows a layered Spring Boot architecture.

## 1. Application Layers

```mermaid
flowchart TD

    Client["Client / Postman / Storefront"]

    Security["Spring Security<br/>HTTP Basic Authentication<br/>BCrypt and RBAC"]

    Controllers["Controller Layer"]
    DTO["Request and Response DTOs"]
    Services["Service Layer"]
    Rules["Category Rules"]
    Repositories["Repository Layer"]
    Entities["JPA Entities"]
    Database[("Oracle Database")]

    ExchangeRate["ExchangeRateClient"]
    ExternalAPI["External Exchange Rate API"]

    InvoiceWriter["InvoiceFileWriter"]
    FileSystem[("Invoice Files")]

    ExceptionHandler["GlobalExceptionHandler"]
    Logging["Application Logging"]

    Client --> Security
    Security --> Controllers

    Controllers <--> DTO
    Controllers --> Services

    Services --> Rules
    Services --> Repositories
    Services --> ExchangeRate
    Services --> InvoiceWriter

    Repositories --> Entities
    Entities --> Database

    ExchangeRate --> ExternalAPI
    InvoiceWriter --> FileSystem

    Controllers -. exceptions .-> ExceptionHandler
    Services -. exceptions .-> ExceptionHandler

    Services -. logs .-> Logging
    ExceptionHandler -. logs .-> Logging
```

## 2. Layer Responsibilities

| Layer | Responsibility |
|---|---|
| Controllers | Receive HTTP requests and return responses |
| DTOs | Transfer and validate request and response data |
| Services | Implement business logic and transactions |
| Repositories | Perform database operations |
| Models | Represent persistent JPA entities |
| Rules | Implement category-specific business rules |
| Configuration | Configure security, beans and demonstration data |
| Exceptions | Handle application errors consistently |
| Enums | Define supported application values |

## 3. Category Polymorphism

```mermaid
classDiagram

    class CategoryRule {
        <<interface>>
        +validate(Product product)
        +extraFee(BigDecimal price) BigDecimal
    }

    class BaseCategoryRule {
        <<abstract>>
        +validate(Product product)
        +extraFee(BigDecimal price) BigDecimal
    }

    class ElectronicsRule
    class ClothesRule
    class FurnitureRule
    class ToysRule

    class CategoryRuleConfig
    class ProductService
    class InvoiceService

    CategoryRule <|.. BaseCategoryRule

    BaseCategoryRule <|-- ElectronicsRule
    BaseCategoryRule <|-- ClothesRule
    BaseCategoryRule <|-- FurnitureRule
    BaseCategoryRule <|-- ToysRule

    CategoryRuleConfig ..> CategoryRule

    ProductService ..> CategoryRule : validates products
    InvoiceService ..> CategoryRule : calculates fees
```

Category-specific rules are implemented using inheritance
and polymorphism instead of placing all category logic
inside one service.

## 4. Currency Conversion

```mermaid
classDiagram

    class ExchangeRateClient {
        <<interface>>
    }

    class UnirestExchangeRateClient

    class ProductService

    ExchangeRateClient <|.. UnirestExchangeRateClient

    ProductService ..> ExchangeRateClient
```

The interface separates product business logic from the
external exchange rate implementation.

## 5. Inventory Scanning

### Current Implementation

```mermaid
flowchart TD

    ScanController --> ScanService
    InventoryScanController --> ScanService

    ScanService --> Decoder["Sequence Decoding Logic"]
    ScanService --> ProductRepository
    ScanService --> ScanRecordRepository

    ProductRepository --> Product
    ScanRecordRepository --> ScanRecord

    DemoDataSeeder --> ScanService
```

At the reviewed commit, sequence decoding is implemented
inside ScanService.

### Required Decoder Abstraction

```mermaid
classDiagram

    class SequenceDecoder {
        <<interface>>
    }

    class BarcodeSequenceDecoder

    class ScanService

    SequenceDecoder <|.. BarcodeSequenceDecoder

    ScanService ..> SequenceDecoder
```

The separate decoder interface and implementation shown above
represent the proposed architecture.

This section must be updated to match the final implementation
after the decoder feature is merged.

## 6. Object-Oriented Programming

| Concept | Application Example |
|---|---|
| Encapsulation | Entity attributes and controlled access |
| Abstraction | CategoryRule and ExchangeRateClient interfaces |
| Inheritance | Category rule implementations |
| Polymorphism | Category-specific validation and fees |
| Composition | CustomerOrder containing OrderItems |

## 7. Clean Code Principles

- Single Responsibility Principle.
- Separation of concerns.
- Constructor dependency injection.
- DTO-based API communication.
- Centralized exception handling.
- Reusable business rules.
- Transactional service operations.
- Role-based authorization.
- Resource ownership validation.
- Application logging.
