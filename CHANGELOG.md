
# Changelog

All major changes to RedStack Bazaar - Team Invictus
are documented in this file.

## [0.0.1-SNAPSHOT]

### Authentication and Security

- Implemented HTTP Basic authentication.
- Implemented BCrypt password encoding.
- Added role-based access control.
- Added ADMIN, CUSTOMER, VENDOR and STAFF roles.
- Added user registration.
- Added method-level authorization.
- Added resource ownership checks.

### Vendor Management

- Added vendor profile management.
- Added vendor approval and status management.
- Added vendor and product relationships.

### Product Management

- Added product creation, retrieval, updating and deletion.
- Added product category validation.
- Added four product categories:
    - Electronics
    - Clothes
    - Furniture
    - Toys
- Implemented category rules using polymorphism.
- Added optimistic locking through product versioning.

### Currency Conversion

- Added external exchange rate integration.
- Implemented Unirest HTTP client.
- Added exchange rate client abstraction.
- Added exchange rate error handling.

### Order Management

- Added multi-item checkout.
- Added quantity and stock validation.
- Added transactional order processing.
- Added automatic inventory reduction.
- Added order status management.
- Added stock restoration when orders are cancelled.

### Invoice Management

- Added automatic invoice generation.
- Added unique invoice numbering.
- Added subtotal, category fees and VAT calculation.
- Added invoice file generation and download.
- Added invoice ownership checks.
- Added invoice file cleanup on transaction rollback.

### Inventory Scanning

- Added barcode sequence decoding.
- Added delivery scanning.
- Added automatic stock increases.
- Added scan history.
- Added scan correction and deletion.
- Added inventory scan records.

### Administrative Reports

- Added category revenue reports.
- Added vendor revenue reports.
- Added top product reports.
- Added low-stock reports.

### Error Handling and Logging

- Added centralized exception handling.
- Added consistent API error responses.
- Added application logging configuration.
- Added validation and conflict responses.

### Customer Storefront

- Added customer-facing storefront.
- Added product browsing.
- Added customer checkout interface.

### Demo Data

- Added demonstration user accounts.
- Added demonstration vendor profiles.
- Added demonstration products.
- Added demonstration orders and invoices.
- Added demonstration inventory scans.
- Added scan seeding through ScanService.
- Preserved low-stock products for reporting.

### Concurrent Checkout - F10 (Bonus)

- Added OrderConcurrencyIntegrationTest.
- Added five repeated concurrent checkout scenarios.
- Added sold-out product conflict testing.
- Added product version verification.
- Added stock consistency verification.
- Added order and invoice consistency verification.
- Added invoice file verification.

### Testing

- Added security integration tests.
- Added storefront integration tests.
- Added category rule tests.
- Added product service tests.
- Added currency conversion tests.
- Added order controller integration tests.
- Added checkout integration tests.
- Added concurrent checkout integration tests.
- Added invoice service and file writer tests.
- Added API error integration tests.

### Documentation

- Added API documentation.
- Added shared Postman collection and environment.
- Updated project README.
- Added project version file.
- Added UML diagrams.
- Added final verification checklist.

### Pending Final Verification

- Complete mandatory barcode decoder verification.
- Verify all automated tests.
- Verify Oracle database startup.
- Verify repeated application startup.
- Verify the complete integrated demonstration.
- Confirm Spring Boot and JUnit requirements.
- Confirm remaining mandatory and bonus features.
