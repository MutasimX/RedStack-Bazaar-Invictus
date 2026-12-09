
# Final Project Verification

## RedStack Bazaar - Team Invictus

## 1. Project Information

| Item | Details |
|---|---|
| Project | RedStack Bazaar |
| Team | Invictus |
| Repository | https://github.com/MutasimX/RedStack-Bazaar-Invictus |
| Verification Issue | #105 |
| Responsible Member | Mutasim |
| Reviewed Commit | ce1d4f2 |
| Final Commit | Pending |
| Version | 0.0.1-SNAPSHOT |
| Verification Date | Pending |
| Final Status | Pending |

## 2. Technology Verification

| Technology | Current Configuration | Status |
|---|---|---|
| Java | 17 | Verify installed version |
| Spring Boot | 4.2.0 declared in pom.xml | Trainer confirmation required |
| Maven | Maven Wrapper | Pending verification |
| Database | Oracle Free | Pending verification |
| Test Database | H2 | Pending verification |
| Testing Framework | JUnit Jupiter | Verify resolved version |
| Authentication | HTTP Basic | Pending live verification |
| Password Encoding | BCrypt | Pending live verification |

The challenge requires Spring Boot 3 and JUnit 5.

The current pom.xml declares Spring Boot 4.2.0.
Confirm the discrepancy with the trainer before changing
the Spring Boot version.

## 3. Environment Verification

Run the following commands from the project root.

### Java and Maven

```powershell
java -version
.\mvnw.cmd -version
```

### Dependencies

```powershell
.\mvnw.cmd dependency:tree
```

### Git Commit

```powershell
git branch --show-current
git rev-parse HEAD
git status
```

### Oracle Database

Use an isolated demonstration database.

```powershell
docker compose up -d
docker compose ps
docker compose logs --tail=100
```

Wait until the Oracle database is ready before starting
the application.

### Automated Tests

```powershell
.\mvnw.cmd clean test
```

### Application Build

```powershell
.\mvnw.cmd clean package
```

### Application Startup

```powershell
.\mvnw.cmd spring-boot:run
```

## 4. Build and Test Results

| Verification | Result |
|---|---|
| Maven dependency resolution | Pending |
| Application compilation | Pending |
| Original 21 tests | Pending |
| Additional tests | Pending |
| Concurrent checkout tests | Pending |
| Complete test suite | Pending |
| Maven package | Pending |
| Application startup | Pending |

### Final Test Summary

| Metric | Result |
|---|---|
| Tests executed | Pending |
| Tests passed | Pending |
| Failures | Pending |
| Errors | Pending |
| Skipped | Pending |
| Build status | Pending |

### Test Classes

- [ ] SecurityIntegrationTest
- [ ] StorefrontIntegrationTest
- [ ] OrderControllerIntegrationTest
- [ ] ProductCurrencyIntegrationTest
- [ ] ApiErrorIntegrationTest
- [ ] CategoryRuleTest
- [ ] InvoiceFileWriterTest
- [ ] InvoiceServiceTest
- [ ] OrderCheckoutIntegrationTest
- [ ] OrderConcurrencyIntegrationTest
- [ ] ProductServiceTest
- [ ] UnirestExchangeRateClientTest
- [ ] Mandatory barcode decoder tests
- [ ] Any additional merged tests

## 5. Oracle Database Verification

- [ ] Oracle container starts successfully.
- [ ] Database health check passes.
- [ ] Application connects to Oracle.
- [ ] Required tables are created.
- [ ] Entity relationships are created.
- [ ] Admin account is seeded.
- [ ] Demo users are seeded when enabled.
- [ ] Demo vendors are seeded.
- [ ] Demo products are seeded.
- [ ] Demo orders and invoices are seeded.
- [ ] Demo inventory scans are seeded.
- [ ] Application restarts successfully.
- [ ] Repeat startup does not duplicate demo data.

## 6. Security Verification

- [ ] HTTP Basic authentication works.
- [ ] Passwords are encoded using BCrypt.
- [ ] Invalid credentials are rejected.
- [ ] ADMIN permissions are enforced.
- [ ] CUSTOMER permissions are enforced.
- [ ] VENDOR permissions are enforced.
- [ ] STAFF permissions are enforced.
- [ ] Resource ownership checks work.
- [ ] Unauthorized operations are rejected.
- [ ] No production credentials are committed.
- [ ] Public endpoints remain accessible.

## 7. Integrated Demonstration

| Order | Demonstration Step | Result |
|---|---|---|
| 1 | Start Oracle database | Pending |
| 2 | Start application | Pending |
| 3 | Open Swagger documentation | Pending |
| 4 | Register vendor | Pending |
| 5 | Approve vendor | Pending |
| 6 | Create product | Pending |
| 7 | Validate product category | Pending |
| 8 | Perform inventory delivery scan | Pending |
| 9 | Verify updated stock | Pending |
| 10 | Register or authenticate customer | Pending |
| 11 | Perform multi-item checkout | Pending |
| 12 | Verify stock reduction | Pending |
| 13 | Verify generated invoice | Pending |
| 14 | Download invoice | Pending |
| 15 | Update order status | Pending |
| 16 | Verify administrative reports | Pending |
| 17 | Verify customer storefront | Pending |
| 18 | Verify public barcode decoder | Pending |

## 8. Mandatory Barcode Examples

Use the eight published examples from the challenge PDF.

| Example | Expected Result | Actual Result | Status |
|---|---|---|---|
| Example 1 | Pending | Pending | Pending |
| Example 2 | Pending | Pending | Pending |
| Example 3 | Pending | Pending | Pending |
| Example 4 | Pending | Pending | Pending |
| Example 5 | Pending | Pending | Pending |
| Example 6 | Pending | Pending | Pending |
| Example 7 | Pending | Pending | Pending |
| Example 8 | Pending | Pending | Pending |

### Decoder Edge Cases

- [ ] Empty input.
- [ ] Invalid characters.
- [ ] Incomplete sequences.
- [ ] Invalid sequence structure.
- [ ] Other required edge cases from the challenge.

## 9. Bonus Features

| Feature | Implementation | Verification |
|---|---|---|
| F10 - Concurrent Checkout | Merged through PR #121 | Pending |
| F16 | Pending confirmation | Pending |

Bonus features are tracked separately from mandatory features.

## 10. Code Quality Review

- [ ] Controllers contain HTTP handling logic.
- [ ] Services contain business logic.
- [ ] Repositories contain database access logic.
- [ ] DTOs are used for API communication.
- [ ] Request validation is implemented.
- [ ] Category polymorphism is implemented.
- [ ] Decoder abstraction is implemented.
- [ ] Transactions are used where required.
- [ ] Optimistic locking is implemented.
- [ ] Exception handling is centralized.
- [ ] Application logging is implemented.
- [ ] Confirmed unused placeholders are removed.
- [ ] No unnecessary code remains.
- [ ] No hard-coded production secrets remain.

## 11. Feature Ownership

Record the final owners using GitHub issues and merged
pull requests.

| Feature | Owner | Pull Request | Verified |
|---|---|---|---|
| F1 | Pending | Pending | No |
| F2 | Pending | Pending | No |
| F3 | Pending | Pending | No |
| F4 | Pending | Pending | No |
| F5 | Pending | Pending | No |
| F6 | Pending | Pending | No |
| F7 | Pending | Pending | No |
| F8 | Pending | Pending | No |
| F9 | Pending | Pending | No |
| F10 - Bonus | Mutasim | #121 | Pending |
| F11 | Pending | Pending | No |
| F12 | Pending | Pending | No |
| F13 | Pending | Pending | No |
| F14 | Pending | Pending | No |
| F15 | Pending | Pending | No |
| F16 - Bonus | Pending | Pending | No |

Each team member must own at least two features and
be able to explain their own work and a teammate's feature.

## 12. Documentation Verification

- [ ] README.md is updated.
- [ ] CHANGELOG.md is completed.
- [ ] version.txt matches pom.xml.
- [ ] Use case diagram is completed.
- [ ] Entity relationship diagram is completed.
- [ ] Application architecture diagram is completed.
- [ ] Checkout sequence diagram is completed.
- [ ] API documentation is updated.
- [ ] Postman collection is updated.
- [ ] Environment variables are documented.
- [ ] Setup and execution instructions are documented.
- [ ] AI usage is disclosed.

## 13. GitHub Verification

- [ ] All mandatory features are merged.
- [ ] Pull requests are reviewed.
- [ ] Main branch protection is enabled.
- [ ] Direct pushes to main are restricted.
- [ ] Force pushes are restricted.
- [ ] All team members have repository access.
- [ ] Trainer has repository access.
- [ ] Final commit is recorded.

## 14. Failures and Retesting

| Date | Failure | Cause | Solution | Retest Result |
|---|---|---|---|---|
| Pending | Pending | Pending | Pending | Pending |

Record actual failures and their solutions here.

Do not mark a failed verification as passed until it has
been corrected and successfully retested.

## 15. Demonstration Preparation

### Ten-Minute Demonstration

| Time | Topic |
|---|---|
| 1 minute | Project introduction and architecture |
| 1 minute | Authentication and security |
| 1 minute | Vendor and product management |
| 1 minute | Inventory scanning |
| 2 minutes | Checkout and invoice generation |
| 1 minute | Order management |
| 1 minute | Administrative reports |
| 1 minute | Testing and concurrent checkout |
| 1 minute | Conclusion and remaining limitations |

### Team Preparation

- [ ] Each member understands their assigned features.
- [ ] Each member understands a teammate's feature.
- [ ] Demonstration accounts are prepared.
- [ ] Postman requests are prepared.
- [ ] Demonstration data is prepared.
- [ ] Complete demonstration is rehearsed.
- [ ] Team is prepared for technical questions.

## 16. Project Links

- [GitHub Repository](https://github.com/MutasimX/RedStack-Bazaar-Invictus)
- [Project README](../README.md)
- [Changelog](../CHANGELOG.md)
- [API Documentation](api.md)
- [API Errors and Logging](api-errors-and-logging.md)
- [Postman Collection](../postman/Invictus.postman_collection.json)
- [Postman Environment](../postman/Invictus.local.postman_environment.json)
- [Use Case Diagram](uml/use-case.md)
- [Entity Diagram](uml/entity-diagram.md)
- [Application Architecture](uml/application-layers.md)
- [Checkout Sequence](uml/checkout-sequence.md)

### Local Application Links

- Application: http://localhost:8080
- Swagger UI: http://localhost:8080/docs
- OpenAPI: http://localhost:8080/v3/api-docs
- Storefront: http://localhost:8080/shop/

Demo credentials must be supplied through local environment
configuration and must not be committed to the repository.

## 17. Final Sign-Off

| Requirement | Status |
|---|---|
| Mandatory features completed | Pending |
| Automated tests passed | Pending |
| Oracle integration verified | Pending |
| Documentation completed | Pending |
| Security verified | Pending |
| Demonstration rehearsed | Pending |
| Project ready for submission | Pending |

Final verification must be completed against the final
merged main branch before submission.
