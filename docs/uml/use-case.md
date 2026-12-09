# Use Case Diagram

## RedStack Bazaar - Team Invictus

The diagram presents the main actors and their interactions
with the application.

```mermaid
flowchart LR

    Guest((Guest))
    Customer((Customer))
    Vendor((Vendor))
    Staff((Staff))
    Admin((Admin))

    subgraph Bazaar["RedStack Bazaar System"]

        Register([Register Account])
        Login([Authenticate])
        Browse([Browse Products])
        Decode([Decode Barcode])

        Checkout([Place Order])
        Orders([View Own Orders])
        Invoice([Download Own Invoice])

        VendorProfile([Manage Vendor Profile])
        Products([Manage Own Products])

        Delivery([Receive Delivery])
        ScanHistory([View Scan History])
        CorrectScan([Correct Scan])
        DeleteScan([Delete Scan])

        Users([Manage Users])
        ApproveVendor([Manage Vendor Status])
        ManageOrders([Manage Orders])
        UpdateStatus([Update Order Status])
        Reports([View Reports])
        AdminInvoices([Access Invoices])

        ValidateStock([Validate Stock])
        ReduceStock([Reduce Stock])
        GenerateInvoice([Generate Invoice])
        IncreaseStock([Increase Stock])

    end

    Guest --> Register
    Guest --> Browse
    Guest --> Decode

    Customer --> Login
    Customer --> Browse
    Customer --> Checkout
    Customer --> Orders
    Customer --> Invoice

    Vendor --> Login
    Vendor --> VendorProfile
    Vendor --> Products

    Staff --> Login
    Staff --> Delivery
    Staff --> ScanHistory

    Admin --> Login
    Admin --> Users
    Admin --> ApproveVendor
    Admin --> ManageOrders
    Admin --> UpdateStatus
    Admin --> Reports
    Admin --> AdminInvoices
    Admin --> ScanHistory
    Admin --> CorrectScan
    Admin --> DeleteScan

    Checkout -. includes .-> ValidateStock
    Checkout -. includes .-> ReduceStock
    Checkout -. includes .-> GenerateInvoice

    Delivery -. includes .-> Decode
    Delivery -. includes .-> IncreaseStock
```

## Actors

| Actor | Responsibility |
|---|---|
| Guest | Registration, product browsing and public decoding |
| Customer | Checkout, own orders and own invoices |
| Vendor | Vendor profile and owned product management |
| Staff | Inventory delivery scanning |
| Admin | Administration, approvals, reports and order management |

## Security

- HTTP Basic authentication is used.
- Passwords are encoded using BCrypt.
- Protected operations require appropriate roles.
- Ownership checks protect user-specific resources.
- Public operations do not require authentication.

The diagram represents the main application use cases.
Detailed endpoint permissions are documented in
[API Documentation](../api.md).
