# Invictus API walkthrough

Import the [Postman collection](../postman/Invictus.postman_collection.json) and [local environment template](../postman/Invictus.local.postman_environment.json), then select **Invictus local template**. Set the variable values locally. The template contains no credentials. Requests use HTTP Basic from per-role variables or explicitly select No Auth. The collection records the method, path, headers, body where applicable, allowed roles and expected status on each request.

## Run the collection

1. Start the application on a local demo database and set `baseUrl` if it differs from `http://localhost:8080`. Enter `adminEmail` and `adminPassword` for the seeded admin.
2. Run **01 Public and route smoke**. It checks the catalog, public decoder, Swagger/OpenAPI, an admin login and representative anonymous errors.
3. Fill `customerEmail`, `otherCustomerEmail`, `vendorEmail`, `staffEmail` and their corresponding password variables with local fixtures. Run **02 Role identities** to confirm each login and its role.
4. To run **03 Registration and vendor lifecycle**, provide a disposable `registrationPassword`. The folder creates new accounts, promotes one, captures its pending shop ID and exercises approval and blocking. Run it only against a disposable database.
5. For **04 Checkout, invoice and order status**, set `productId` to an in-stock product owned by the configured vendor and `otherProductId` to an in-stock product owned by a different vendor. Checkout captures `orderId` and `invoiceId`. It creates an invoice and cancels the new order after verifying its permissions. Run it only against a disposable database.

The folder descriptions identify writes. The collection has no executable scan-history clearing request. Do not export an environment after filling in credentials.


## Barcode decoding

`GET /api/scanner/decode?input=...` is a public endpoint that decodes a barcode sequence and returns a JSON array of reading values.

If the sequence ends before a box supplies all of its declared readings, the decoder returns the sum of the readings received for that incomplete box.

**Example — incomplete box**

Request:

`GET /api/scanner/decode?input=cb`

The sequence `cb` declares three readings (`c`), supplies one reading worth two (`b`), and then ends.

Response:

HTTP `200 OK`

```json
[2]
```

This behavior is different from:

- **Empty input:** Returns HTTP `200` with an empty array `[]`.
- **Invalid characters:** Returns HTTP `400`.




## Permission matrix

These are the outcomes asserted by the collection. The approved-vendor requirement for product writes is tracked separately below.

| Actor | Checks |
|---|---|
| Anonymous | Catalog, decoder and API documentation `200`. Protected profile `401` with a Basic challenge. Registration `201`, duplicate email `409` and privileged self-registration `400`. |
| CUSTOMER | Own profile and order `200`, checkout `201`, insufficient stock `409` and own invoice download `200`. Another customer's order and invoice, role editing and status updates `403`. |
| VENDOR | Own profile `200`, shop creation `201` with `PENDING` status, and only its own order lines `200`. Vendor approval attempt `403`. |
| STAFF | Own profile `200`, moving a new order to `PAID` and then cancelling `200`. Listing orders `403` and repeating cancellation `400`. |
| ADMIN | Own profile `200`, changing an account role `200`, approving and blocking a disposable vendor `200`, and reading a customer's invoice `200`. |

## Pending routes and fixtures

| Owning issue | Checks to add when merged |
|---|---|
| [#93](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/93) | `POST /api/products`, `PUT /api/products/{id}` and `DELETE /api/products/{id}` are present but owner resolution throws. Verify approved-owner and admin writes, cross-vendor edits and pending or blocked sellers. |
| [#99](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/99) | `GET /api/admin/reports/top-products`, `/revenue-by-vendor`, `/revenue-by-category` and `/low-stock` under the same prefix. Expected ADMIN `200`, anonymous `401`, other roles `403`. |
| [#102](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/102) | `POST /api/inventory/scans` expected `201` for STAFF or ADMIN, with `productId` and `sequence` in the body. Capture `scanId`, then verify history list and detail with those roles. Verify admin-only correction and isolate admin-only `DELETE /api/inventory/scans` for a disposable database. |
| [#101](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/101) | Complete Oracle demo fixtures. Until then, supply the role accounts and products described above to run all available folders. |
| [#98](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/98), [#97](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/97) | Verify invalid-barcode rejection and live currency conversion when their implementations land. |

Checkout status and rollback coverage in [#95](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/95) and invoice numbering in [#94](https://github.com/MutasimX/RedStack-Bazaar-Invictus/issues/94) are still tracked by their owners. The collection exercises the existing checkout and invoice routes.

## Verification results

Checked against main at `b9c934b`.

| Run | Result |
|---|---|
| Maven clean verify | 35 tests passed. |
| Newman against local Oracle | The read-only smoke folder passed 8 requests and 16 assertions, including anonymous routes, the published OpenAPI contract and the seeded admin profile. |
| Newman against the live application with disposable H2 fixtures | All 39 requests and 77 assertions passed across anonymous, CUSTOMER, VENDOR, STAFF and ADMIN access. This included insufficient-stock conflict, invoice download, cross-account denial, vendor line filtering and order cancellation. |

Full Oracle verification still needs the demo fixtures and the pending routes listed above.
