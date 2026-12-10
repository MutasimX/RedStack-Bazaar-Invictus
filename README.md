# Team Invictus 
— Unconquered. — Undefeated. — Unbroken.

Invictus means unconquered, undefeated, and unbroken. It represents our team's determination, resilience, and commitment to overcoming challenges and succeeding together.

# Project RedStack-Bazaar
RedStack Bazaar is a collaborative software development project developed by Team Invictus as part of the CodeLine RedStack training program.

## Project structure and Java naming

RedStack Bazaar is a multi-vendor store API. Vendors list products, customers place orders, staff receive stock by scanning deliveries, and admins manage accounts and reports.

The base package is `com.RedStack.Bazaar`. The layout below lists the current project files and the target files for the remaining features. A package entry such as `models` means `com.RedStack.Bazaar.models`. Each Java type listed under a package has a file of the same name with the `.java` extension.

```text
RedStack-Bazaar-Invictus/
├── README.md
├── pom.xml
├── docker-compose.yaml
├── mvnw
├── mvnw.cmd
├── .gitattributes
├── .gitignore
├── .mvn/wrapper/maven-wrapper.properties
└── src/
    ├── main/
    │   ├── java/com/RedStack/Bazaar/
    │   │   ├── BazaarApplication.java
    │   │   ├── config/
    │   │   ├── controllers/
    │   │   ├── dto/
    │   │   ├── enums/
    │   │   ├── exceptions/
    │   │   ├── models/
    │   │   ├── repositories/
    │   │   ├── scanner/       (planned)
    │   │   ├── services/
    │   │   └── validation/    (planned)
    │   └── resources/application.properties
    └── test/java/com/RedStack/Bazaar/   (mirror the package under test)
```

### Package and file index

The existing entry point `BazaarApplication.java` also declares the OpenAPI metadata. `config/SecurityConfig.java` defines HTTP Basic and the security filter chain. Database and Swagger settings live in `src/main/resources/application.properties`.

| Package | Existing files on main | Target files for remaining work |
|---|---|---|
| `models` | `AppUser.java`, `Product.java`, `VendorProfile.java` | `CustomerOrder.java`, `Invoice.java`, `OrderItem.java`, `ScanRecord.java` |
| `enums` | `AuthProvider.java`, `Category.java`, `Roles.java`, `VendorStatus.java` | `OrderStatus.java` |
| `repositories` | `AppUserRepository.java`, `VendorProfileRepository.java`, `userRepository.java` (empty) | `CustomerOrderRepository.java`, `InvoiceRepository.java`, `OrderItemRepository.java`, `ProductRepository.java`, `ScanRecordRepository.java` |
| `services` | `AppUserService.java`, `DbUserDetailsService.java`, `ScanService.java`, `VendorProfileService.java`, `userService.java` (empty) | `AdminReportService.java`, `InvoiceService.java`, `OrderItemService.java`, `OrderService.java`, `ProductService.java` |
| `controllers` | `AppUserController.java`, `ScanController.java`, `UserController.java` (empty), `VendorProfileController.java` | `AdminReportController.java`, `InvoiceController.java`, `OrderController.java`, `OrderItemController.java`, `ProductController.java` |
| `dto` | `AppUserRequest.java` (empty), `AppUserResponse.java`, `RegistrationRequest.java`, `RoleUpdateRequest.java`, `ScanRequest.java`, `ScanResponse.java`, `VendorProfileRequest.java`, `VendorProfileResponse.java`, `VendorStatusRequest.java` | `ErrorResponse.java`, `InvoiceResponse.java`, `OrderItemRequest.java`, `OrderItemResponse.java`, `OrderRequest.java`, `OrderResponse.java`, `OrderStatusRequest.java`, `ProductRequest.java`, `ProductResponse.java` |
| `exceptions` | `GlobalExceptionHandler.java` (empty) | `ForbiddenOperationException.java`, `InsufficientStockException.java`, `ResourceNotFoundException.java` |
| `scanner` | — | `BarcodeSequenceDecoder.java`, `SequenceDecoder.java` |
| `validation` | — | `BaseCategoryRule.java`, `CategoryRule.java`, `ClothesRule.java`, `ElectronicsRule.java`, `FurnitureRule.java`, `ToysRule.java` |

The directory scaffold also contains empty files named `controllers/UserController.java`, `dto/AppUserRequest.java`, `repositories/userRepository.java`, and `services/userService.java`. For account work, use the names in [issue #61](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/61) and the existing `AppUserRepository`. For checkout, the entity is `CustomerOrder` and [issue #63](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/63) names its API classes `OrderService` and `OrderController`.

### Entity fields

Use the following Java names and types in `com.RedStack.Bazaar.models`. `AppUser`, `VendorProfile` and `Product` have source files on main. The remaining four rows describe planned models. The relationship column gives the Java field on the entity in that row.

| Entity | Stored fields | JPA relationship fields |
|---|---|---|
| `AppUser` | `UUID id`, `String fullName`, `String email`, `String passwordHash`, `Roles role`, `AuthProvider provider`, `boolean enabled`, `LocalDateTime createdAt` | Vendor and order tables refer to this entity. |
| `VendorProfile` | `UUID id`, `String shopName`, `VendorStatus status` | `AppUser owner` — required, unique `@OneToOne` |
| `Product` | `UUID id`, `String name`, `String description`, `BigDecimal price`, `int stock`, `Category category`, `String size`, `Integer warrantyMonths`, `String material`, `Integer minAge`, `Long version` | `VendorProfile vendor` — `@ManyToOne` |
| `CustomerOrder` | `UUID id`, `OrderStatus status`, `LocalDateTime placedAt` | `AppUser customer` — `@ManyToOne`. `List<OrderItem> items` — `@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)` |
| `OrderItem` | `UUID id`, `int quantity`, `BigDecimal unitPrice` | `CustomerOrder order` and `Product product` — both `@ManyToOne` |
| `Invoice` | `UUID id`, `String invoiceNumber`, `BigDecimal subtotal`, `BigDecimal fees`, `BigDecimal vat`, `BigDecimal total`, `String filePath`, `LocalDateTime issuedAt` | `CustomerOrder order` — required, unique `@OneToOne` |
| `ScanRecord` | `UUID id`, `LocalDateTime timestamp`, `String sourceIp`, `String input`, `String output` | `Product product` and `AppUser scannedBy` — both `@ManyToOne` |

Generate UUID primary keys and persist enums with `@Enumerated(EnumType.STRING)`. Use `@Version` on `Product.version`. Capture `OrderItem.unitPrice` at checkout so a later catalog price change preserves the original invoice. The order item owns the order foreign key, so both sides of the mapping must use the field name `order`.

### Enums

| File and Java type | Values | Entity field |
|---|---|---|
| `Roles.java` · `Roles` | `ADMIN`, `STAFF`, `VENDOR`, `CUSTOMER` | `AppUser.role` |
| `AuthProvider.java` · `AuthProvider` | `LOCAL`, `GOOGLE` | `AppUser.provider` |
| `VendorStatus.java` · `VendorStatus` | `PENDING`, `APPROVED`, `BLOCKED` | `VendorProfile.status` |
| `Category.java` · `Category` | `CLOTHES`, `ELECTRONICS`, `FURNITURE`, `TOYS` | `Product.category` |
| `OrderStatus.java` · `OrderStatus` | `PLACED`, `PAID`, `SHIPPED`, `DELIVERED`, `CANCELLED` | `CustomerOrder.status` |

### Request and response DTOs

Keep DTOs together in `com.RedStack.Bazaar.dto`, following the vendor profile implementation. These names follow the assigned API tickets. Each name below corresponds to one `.java` file.

| API area | Request DTOs | Response DTOs |
|---|---|---|
| Account | `RegistrationRequest`, `RoleUpdateRequest` | `AppUserResponse` |
| Vendor | `VendorProfileRequest`, `VendorStatusRequest` | `VendorProfileResponse` |
| Catalog | `ProductRequest` | `ProductResponse` |
| Checkout | `OrderRequest`, `OrderItemRequest`, `OrderStatusRequest` | `OrderResponse`, `OrderItemResponse` |
| Invoice | Download uses the invoice ID from the route. | `InvoiceResponse` for metadata, a text file for the download |
| Inventory | `ScanRequest` | `ScanResponse` for stock intake, a JSON integer array for the public decoder |
| Errors | — | `ErrorResponse` |

Use object references in entities and IDs in API payloads. For example, `OrderItemRequest` carries `productId` and `quantity`. The service loads `Product product` and captures its price. `ScanRequest` carries `productId` and `sequence`. The intake response uses `scanId`, `boxes`, `unitsAdded`, `stockNow`, and `scannedBy`.

### Working across packages

1. Put a Java class in the package matching its folder. For example, `models/Product.java` begins with `package com.RedStack.Bazaar.models;`.
2. Controllers accept validated request DTOs and delegate to services. Services apply ownership and business rules and use repositories for storage. Return response DTOs from JSON endpoints. Keep password hashes inside the application.
3. Use `UUID` for IDs, `BigDecimal` for money, PascalCase for types, and camelCase for fields and methods. Use `lineTotal()` for quantity multiplied by the captured unit price.
4. Mirror production packages under `src/test/java/com/RedStack/Bazaar/`. Examples include `services/ProductServiceTest.java` and `scanner/BarcodeSequenceDecoderTest.java`.
5. Share a team update when you start work, change a shared type or field, or open a PR for review.


## Concurrent Checkout - F10 (Bonus)

Concurrent checkout is protected through optimistic locking
using the Product version field.

OrderConcurrencyIntegrationTest verifies:

- Concurrent purchases of the last available unit.
- One successful checkout and one conflict response.
- Correct product stock and version updates.
- No duplicate orders, order items or invoices.
- Correct invoice file generation.
- Rejection of checkout when stock is unavailable.

The concurrent scenario is repeated five times.

## Demo Data Seeding

On startup, `DemoDataSeeder` fills an empty database with demo data so every feature can be shown (F3).
It only runs when `DEMO_ENABLED=true`. By default it is off, and the app starts without any demo settings.

### What gets created

| Data | Amount | Details |
|---|---|---|
| Admin | 1 | Created by `AdminSeeder` from `ADMIN_EMAIL` / `ADMIN_PASSWORD` (always, not only in demo mode) |
| Staff | 1 | `staff@redstack.om` |
| Customers | 2 | `customer1@redstack.om`, `customer2@redstack.om` |
| Vendors | 3 | `vendor1@redstack.om` (Muscat Fashion), `vendor2@redstack.om` (Oman Tech), `vendor3@redstack.om` (Home and Play) |
| Shops | 3 | All APPROVED |
| Products | 20 | 5 per category (CLOTHES, ELECTRONICS, FURNITURE, TOYS). 4 of them have fewer than 5 units for the low-stock report |
| Orders | 2 | Placed through `OrderService` (5 order lines in total), so stock is reduced |
| Invoices | 2 | One per order, saved in Oracle and written to `invoices/` |
| Scans | 3 | Received through `ScanService` by the staff account, so stock goes up |

All demo accounts sign in with the password in `DEMO_PASSWORD`. Passwords are stored with BCrypt.

### Configuration

Put these values in a `.env` file in the project root (next to `docker-compose.yaml`).
`.env` is ignored by git: never commit it, and never paste real values into issues, PRs or AI tools.

```properties
# Oracle container (docker-compose.yaml)
ORACLE_PASSWORD=<choose-a-password>
APP_USER=<db-user>
APP_USER_PASSWORD=<db-password>

# Database connection (must match APP_USER / APP_USER_PASSWORD)
DB_URL=jdbc:oracle:thin:@localhost:1521/FREEPDB1
DB_USERNAME=<db-user>
DB_PASSWORD=<db-password>
DB_DRIVER=oracle.jdbc.OracleDriver
JPA_DDL_AUTO=update
JPA_SHOW_SQL=false

# Swagger
SPRINGDOC_API_DOCS_PATH=/v3/api-docs
SPRINGDOC_SWAGGER_UI_PATH=/docs

# First admin (always required)
ADMIN_EMAIL=<admin-email>
ADMIN_PASSWORD=<admin-password>

# Demo data
DEMO_ENABLED=true
DEMO_PASSWORD=<demo-password>
```

The exchange-rate settings (`EXCHANGE_RATE_BASE_URL`, `EXCHANGE_RATE_CONNECT_TIMEOUT_MS`,
`EXCHANGE_RATE_REQUEST_TIMEOUT_MS`) have defaults and can be left out.

### Run it on Windows (PowerShell)

Use an **isolated** database that only you use, never a shared one. Demo data is only created when the tables are empty.

```powershell
docker compose up -d
docker compose logs -f db
```

Wait for `DATABASE IS READY TO USE!`, press `Ctrl+C`, then start the app:

```powershell
.\mvnw.cmd spring-boot:run
```

The log shows `Demo products created`, `Demo orders and invoices created` and `Demo scans created`.
Swagger is at http://localhost:8080/docs and the web UI at http://localhost:8080/shop.

To start again from an empty demo database (this deletes **all** data in your local Oracle volume, so only do it on your own isolated database):

```powershell
docker compose down -v
docker compose up -d
```

### Check the seeded counts

Open SQL*Plus in the container (it asks for the `APP_USER_PASSWORD`):

```powershell
docker exec -it invictus-oracle sqlplus <db-user>@FREEPDB1
```

```sql
SELECT 'users', COUNT(*) FROM app_users
UNION ALL SELECT 'shops', COUNT(*) FROM vendor_profiles
UNION ALL SELECT 'products', COUNT(*) FROM product
UNION ALL SELECT 'orders', COUNT(*) FROM customer_orders
UNION ALL SELECT 'order lines', COUNT(*) FROM order_items
UNION ALL SELECT 'invoices', COUNT(*) FROM invoices
UNION ALL SELECT 'scans', COUNT(*) FROM scan_record;
```

Expected after the first start: users 7, shops 3, products 20, orders 2, order lines 5, invoices 2, scans 3.

### Restarting

Restarting against the same database does not create duplicates:

- users are skipped if their email already exists;
- shops are skipped if the vendor already has one;
- products, orders and scans are only created when their table is empty.

Because scans are not repeated, their stock is not added a second time. The counts stay the same after a restart.

# Contribution Guidelines — Team Invictus

All commands below are for **Windows PowerShell / IntelliJ IDEA Terminal**.

## Initial Setup (One Time Only)

Accept the GitHub collaborator invitation.

Clone the repository:

```powershell
git clone https://github.com/MutasimX/RedStack-Bazaar-Invictus.git
```

Navigate to the project folder:

```powershell
cd RedStack-Bazaar-Invictus
```

Open the project in IntelliJ IDEA and make sure Java 17 is configured.

---

## Contribution Guidelines

### Step 1 — Get Your Ticket

Go to GitHub Issues and copy your assigned ticket ID and title.

### Step 2 — Check Your Current Branch

```powershell
git status
```

Make sure you have no uncommitted changes and switch to the `main` branch.

```powershell
git checkout main
```

### Step 3 — Pull the Latest Changes

Make sure your local project is up to date.

```powershell
git pull origin main
```

### Step 4 — Create a New Branch

Create a new branch from the latest `main` branch.

**Branch naming convention:**

```text
feature/<ticket-id>-<yourname>-<ticket-title>
```

Example:

```powershell
git branch feature/12-mutasim-create-product-api
```

Use lowercase letters and separate words with hyphens.

### Step 5 — Checkout Your New Branch

```powershell
git checkout feature/12-mutasim-create-product-api
```

Verify your current branch:

```powershell
git branch
```

**NOTE:** You can combine Steps 4 and 5 using:

```powershell
git checkout -b feature/12-mutasim-create-product-api
```

### Step 6 — Work on Your Task

Move your ticket to **In Progress** and start working on your assigned task.

### Step 7 — Test Your Changes

Before pushing your changes, run:

```powershell
.\mvnw.cmd clean test
```

Make sure there are no failures or errors and the result shows `BUILD SUCCESS`.

### Step 8 — Commit and Push Your Changes

```powershell
git status
git add .
git commit -m "#12 Implement product API"
```

When pushing a new branch for the first time:

```powershell
git push -u origin feature/12-mutasim-create-product-api
```

For subsequent changes on the same branch:

```powershell
git add .
git commit -m "#12 Update product API"
git push
```

**NOTE:** The upstream command (`-u`) is required only once per new branch.

### Step 9 — Create a Pull Request

Go to GitHub and click **Compare & pull request**.

- Base branch: `main`
- Compare branch: `feature/12-mutasim-create-product-api`
- Title: `#12 - Create Product API`
- Description: Briefly explain your changes.
- Link your ticket by adding `Closes #12` to the description.

Add your reviewers and click **Create pull request**.

### Step 10 — Ready for Review

Move the ticket to **Ready for Review** and share your pull request link in our private Slack channel.

### Step 11 — Wait for Approvals

Wait for at least **3 approvals** from eligible reviewers.

If changes are requested, make the corrections on the same branch, test them, and run:

```powershell
git add .
git commit -m "#12 Address review feedback"
git push
```

The existing pull request will be updated automatically. There is no need to create another pull request.

Request another review if previous approvals are dismissed.

### Step 12 — Squash and Merge

Once you receive at least 3 approvals and all required conditions are satisfied:

- Click **Squash and merge**.
- Confirm the merge.
- Delete the remote feature branch.
- Move the ticket to **Done**.

### Step 13 — Switch Back to Main

```powershell
git checkout main
```

### Step 14 — Pull the Latest Changes

```powershell
git pull origin main
```

### Step 15 — Start a New Task

Repeat the same steps from Step 1 for every new task.

---

## Branch Naming Conventions

```text
<type>/<ticket-id>-<yourname>-<ticket-title>
```

| Type | Example |
|---|---|
| Feature | `feature/12-mutasim-create-product-api` |
| Bug Fix | `fix/15-mutasim-product-validation` |
| Refactoring | `refactor/18-mutasim-product-service` |
| Documentation | `docs/20-mutasim-update-readme` |
| Testing | `test/22-mutasim-product-tests` |
| Configuration | `chore/25-mutasim-update-dependencies` |

## Important Rules

- Never push directly to `main`.
- Never force push to `main`.
- Never merge without at least 3 approvals.
- Always use **Squash and merge**.
- Always pull the latest `main` before creating a new branch.
- One ticket, one branch, one pull request.
- Include the ticket ID, your name, and ticket title in branch names.
- Include the ticket ID in commit messages.
- Always test your changes before pushing.
- Never approve a pull request without reviewing the code.
- Avoid modifying files unrelated to your assigned task.
- Never commit passwords, credentials, or API keys.
- Communicate with the team before modifying shared components.

---

## Useful Git Commands

| Command | Purpose |
|---|---|
| `git status` | Check repository status |
| `git branch` | Check local branches |
| `git branch -a` | Check all branches |
| `git checkout main` | Switch to main |
| `git pull origin main` | Pull latest changes |
| `git checkout -b branch-name` | Create and switch to a branch |
| `git add .` | Stage changes |
| `git commit -m "message"` | Commit changes |
| `git push` | Push changes |
| `git fetch origin` | Retrieve remote updates |
| `git diff` | View unstaged changes |
| `git log --oneline` | View commit history |
| `git remote -v` | Check repository connection |

---

**Team Invictus — One Team. One Vision. One Goal.**

---
