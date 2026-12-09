
# Checkout Sequence Diagram

## RedStack Bazaar - Team Invictus

## 1. Successful Checkout

```mermaid
sequenceDiagram

    actor Customer

    participant Security as Spring Security
    participant Controller as OrderController
    participant Service as OrderService
    participant Items as OrderItemService
    participant Products as ProductRepository
    participant Orders as CustomerOrderRepository
    participant Invoice as InvoiceService
    participant InvoiceRepo as InvoiceRepository
    participant Writer as InvoiceFileWriter
    participant DB as Database
    participant FS as File System

    Customer->>Security: POST /api/orders
    Security->>Security: Authenticate and authorize
    Security->>Controller: Authorized request

    Controller->>Service: placeOrder()

    Note over Service,DB: Begin transaction

    Service->>Service: Resolve customer
    Service->>Service: Create order

    Service->>Items: addItems()

    loop For each requested product

        Items->>Products: findByIdWithOptimisticLock()
        Products->>DB: Read product and version
        DB-->>Products: Product data
        Products-->>Items: Product

        Items->>Items: Validate quantity
        Items->>Items: Validate available stock
        Items->>Items: Reduce stock
        Items->>Items: Create order item

    end

    Items-->>Service: Order items

    Service->>Orders: saveAndFlush()
    Orders->>DB: Save order and check product versions

    alt Product version conflict

        DB-->>Orders: Optimistic locking failure
        Orders-->>Service: Exception

        Note over Service,DB: Roll back transaction

        Service-->>Controller: Conflict exception
        Controller-->>Customer: 409 Conflict

    else Stock update successful

        Orders-->>Service: Saved order

        Service->>Invoice: createFor()
        Invoice->>Invoice: Calculate subtotal
        Invoice->>Invoice: Calculate category fees
        Invoice->>Invoice: Calculate VAT
        Invoice->>Invoice: Generate invoice number

        Invoice->>InvoiceRepo: Save invoice
        InvoiceRepo->>DB: Persist invoice

        Invoice->>Writer: Generate invoice file
        Writer->>FS: Write invoice
        FS-->>Writer: File created
        Writer-->>Invoice: File path

        Invoice->>Invoice: Set file path
        Invoice->>Invoice: Register rollback cleanup

        Invoice-->>Service: Invoice

        Service->>Service: Create order response

        Note over Service,DB: Commit transaction

        Service-->>Controller: OrderResponse
        Controller-->>Customer: 201 Created

    end
```

## 2. Concurrent Checkout - F10

```mermaid
sequenceDiagram

    actor CustomerA as Customer A
    actor CustomerB as Customer B

    participant TransactionA as Transaction A
    participant TransactionB as Transaction B
    participant DB as Database

    Note over DB: Product stock = 1

    par Concurrent product reads

        CustomerA->>TransactionA: Purchase last unit
        TransactionA->>DB: Read product
        DB-->>TransactionA: Stock 1, Version V

    and

        CustomerB->>TransactionB: Purchase last unit
        TransactionB->>DB: Read product
        DB-->>TransactionB: Stock 1, Version V

    end

    TransactionA->>DB: Update stock using Version V
    DB-->>TransactionA: Update successful

    TransactionA->>DB: Save order and invoice
    TransactionA->>DB: Commit transaction

    TransactionA-->>CustomerA: 201 Created

    TransactionB->>DB: Update stock using Version V
    DB-->>TransactionB: Version conflict

    TransactionB->>DB: Roll back transaction
    TransactionB-->>CustomerB: 409 Conflict

    Note over DB: Stock = 0
    Note over DB: Version = V + 1
    Note over DB: Only one successful order and invoice
```

Either customer may win the concurrent checkout.
Customer A is shown as the successful customer for illustration.

## 3. Invoice File Rollback

```mermaid
sequenceDiagram

    participant Service as OrderService
    participant Invoice as InvoiceService
    participant Writer as InvoiceFileWriter
    participant DB as Database
    participant FS as File System

    Service->>Invoice: Create invoice
    Invoice->>DB: Save invoice information
    Invoice->>Writer: Generate invoice file
    Writer->>FS: Write invoice file

    FS-->>Writer: File created
    Writer-->>Invoice: File path

    Invoice->>Invoice: Register rollback cleanup

    alt Transaction commits

        DB-->>Service: Commit successful
        Note over FS: Invoice file is retained

    else Transaction rolls back

        DB-->>Service: Transaction rolled back
        Invoice->>FS: Delete generated invoice file

        Note over DB,FS: Database changes rolled back and file cleaned up

    end
```

## 4. Transaction Management

OrderService handles checkout within a transaction.

The transaction includes:

- Product stock validation.
- Product stock reduction.
- Order creation.
- Order item creation.
- Invoice creation.

If checkout fails, database changes are rolled back.

Invoice files are stored outside the database. Therefore,
transaction rollback cleanup is required to remove generated
files when the associated transaction fails.

## 5. Optimistic Locking

Product versioning protects stock consistency during
concurrent checkout.

When two transactions read the same product version,
only one conflicting update can succeed.

The rejected checkout returns HTTP 409 Conflict.

## 6. Concurrent Checkout Testing

The following integration test verifies concurrent checkout:

`../../src/test/java/com/RedStack/Bazaar/services/OrderConcurrencyIntegrationTest.java`

The test covers:

- Five repeated concurrent checkout scenarios.
- One successful purchase of the last available unit.
- One rejected concurrent purchase.
- Correct product stock.
- Correct product version increment.
- No duplicate orders or order items.
- No duplicate invoices.
- Correct invoice file generation.
- Rejection of an already sold-out product.

Run the test using:

```powershell
.\mvnw.cmd "-Dtest=OrderConcurrencyIntegrationTest" test
```

Actual execution results are recorded in the
[Final Verification Document](../final-verification.md).
