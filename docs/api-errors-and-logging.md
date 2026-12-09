# API errors, logging and Swagger

API errors use five fields. Here is an example from a request without credentials.

```json
{
  "timestamp": "2026-01-01T12:00:00Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Valid HTTP Basic credentials are required.",
  "path": "/api/me"
}
```

A `401` includes the `WWW-Authenticate` Basic challenge. A `403` means the caller lacks permission. Both insufficient stock and concurrent stock conflicts return `409` with the same JSON fields.

Set these Springdoc values in the environment or the project's local `.env`:

```dotenv
SPRINGDOC_SWAGGER_UI_PATH=/docs
SPRINGDOC_API_DOCS_PATH=/v3/api-docs
```

Open `/docs` or `/v3/api-docs` without signing in. In Swagger UI, use **Authorize** with a development account and try `GET /api/me`.

Logback writes to the console and `logs/bazaar.log`. It rolls the file daily, compresses dated archives and keeps seven days of archives. Set `LOGGING_FILE_PATH` to use a different directory.
