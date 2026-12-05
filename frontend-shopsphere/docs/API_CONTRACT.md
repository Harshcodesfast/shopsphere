# ShopSphere API contract

This reference was verified against the controllers, DTOs, mappers, security configurations, and relevant service implementations in the existing backend. No backend files were changed. Base URLs are the local service ports from each `application.properties` file. The Vite dev server proxies `/user-api`, `/product-api`, and `/order-api` to those services so browser requests remain same-origin.

## Shared behavior

- Authenticated requests use `Authorization: Bearer <accessToken>`.
- JWTs are HS256, issued by `user-service`, with `sub` user ID and `roles` claim. The signing key is server-only. Access tokens expire after 15 minutes; refresh tokens after 7 days.
- The backend source contains no application CORS configuration. Use the Vite proxy during development. A production reverse proxy or explicit backend CORS configuration is needed for browser access across origins.
- Product Service and Order Service decode the shared JWT and expect issuer `user-service`. The backend role names are `ROLE_USER`, `ROLE_SUPPORT`, and `ROLE_ADMIN`.
- Examples below show the DTO shape. IDs, timestamps, and token strings are illustrative placeholders, not seeded data.

## User Service — `http://localhost:8081`

### `POST /api/auth/register`

Public. Request `RegisterRequest`:

```json
{"firstName":"Ari","lastName":"Lee","email":"ari@example.com","password":"example-pass-123","phone":"1234567890"}
```

`phone` is optional and limited to 15 characters. Password minimum is 8 characters. Returns HTTP 201 `UserResponse`:

```json
{"id":42,"firstName":"Ari","lastName":"Lee","email":"ari@example.com","phone":"1234567890"}
```

### `POST /api/auth/login`

Public. Request:

```json
{"email":"ari@example.com","password":"example-pass-123"}
```

Returns HTTP 200 `AuthResponse`:

```json
{"accessToken":"<JWT>","refreshToken":"<opaque token>","tokenType":"Bearer","userId":42,"email":"ari@example.com"}
```

### `POST /api/auth/refresh`

Public. Request `{ "refreshToken": "<opaque token>" }`. Returns the same `AuthResponse` shape. Refresh tokens rotate: a successful refresh revokes the submitted refresh token and returns a replacement.

### `POST /api/auth/logout`

Public. Request `{ "refreshToken": "<opaque token>" }`. Returns HTTP 204 with no response body. A bad token is handled as HTTP 401.

### `POST /api/auth/logout-all`

Requires a valid bearer token. Returns HTTP 204. The controller revokes all refresh tokens belonging to the JWT subject. There is no request DTO.

### `GET /api/users/me`

Requires a valid bearer token. Returns `UserResponse` as above. The controller looks up the current user using the JWT `email` claim.

### Google OAuth2

Provider is Google; scopes are `openid`, `profile`, and `email`. Start at `/oauth2/authorization/google`. Callback pattern is `{baseUrl}/login/oauth2/code/{registrationId}`. The success handler requires a verified Google email, creates a `ROLE_USER` account on first sign-in, then writes JSON directly to the callback response:

```json
{"accessToken":"<JWT>","refreshToken":"<opaque token>","tokenType":"Bearer","userId":42,"email":"ari@example.com"}
```

The success handler does not redirect to the frontend, set a token cookie, or post a message to the opener. The frontend can launch OAuth but cannot securely capture these tokens into its SPA session without changing backend behavior. No OAuth client secret belongs in the frontend.

### Other user routes

`POST /api/users`, `GET /api/users`, `GET /api/users/{id}`, and `PUT /api/users/{id}` require authentication. `GET /api/users` and the ID route return a Spring `Page<UserResponse>` and one `UserResponse`, respectively; POST/PUT consume `CreateUserRequest`/`UpdateUserRequest`. `DELETE /api/users/{id}` requires `ROLE_ADMIN` and returns 204. The customer UI does not use these routes; profile editing is not exposed.

User Service validation errors return JSON containing `timestamp`, `status`, `error`, and either `messages` (field map) or `message`. Duplicate registration returns HTTP 409; invalid login/refresh returns HTTP 401. Authorization failures are Spring Security responses.

## Product Service — `http://localhost:8082`

Product GET routes require a valid JWT with `ROLE_USER`, `ROLE_SUPPORT`, or `ROLE_ADMIN`. Product create, update, and delete routes require `ROLE_ADMIN`. Product image upload/delete also require `ROLE_ADMIN`. Image GET is within the authenticated product GET route rule. Inventory reserve/release additionally validate the internal service API key and are not frontend operations. Category GET routes require authentication. Category write routes currently fall through to `.anyRequest().authenticated()` in `SecurityConfig`, so the backend does **not** enforce `ROLE_ADMIN` for category writes; the frontend keeps category management inside its admin-only UI, but that is not a backend permission boundary.

### Catalogue endpoints

| Method and path | Request | Response |
|---|---|---|
| `GET /api/products/paginated` | Spring paging query params: `page`, `size`, `sort` | Spring `Page<ProductResponse>` |
| `GET /api/products/{id}` | Numeric product ID | `ProductResponse` |
| `GET /api/products/search?keyword={keyword}` | Required `keyword` | `ProductResponse[]`; service searches product name |
| `GET /api/products/brand/{brand}` | Brand path segment | `ProductResponse[]` |
| `GET /api/products/available` | — | `ProductResponse[]` |
| `GET /api/categories` | — | `CategoryResponse[]` |
| `GET /api/categories/{id}` | Category ID | `CategoryResponse` |

`ProductResponse` fields: `id`, `name`, `brand`, `description`, `price`, `stockQuantity`, `available`, `imageKey`, `categoryId`, `categoryName`. Example:

```json
{"id":7,"name":"Linen throw","brand":"North House","description":"Soft woven cotton-linen blend","price":79.5,"stockQuantity":12,"available":true,"imageKey":"products/7.webp","categoryId":3,"categoryName":"Home"}
```

Product request DTO for create/update:

```json
{"name":"Linen throw","brand":"North House","description":"Soft woven cotton-linen blend","price":79.5,"stockQuantity":12,"available":true,"categoryId":3}
```

Name/brand are required; `price` must be at least 0.01; `stockQuantity` must be nonnegative; `available` and positive `categoryId` are required.

### Product administration and images

- `POST /api/products` with `ProductRequest` returns 201 `ProductResponse`.
- `PUT /api/products/{id}` with `ProductRequest` returns `ProductResponse`.
- `DELETE /api/products/{id}` returns 204.
- `POST /api/products/{id}/image` consumes multipart form data field `image`; accepts JPEG, PNG, or WebP, maximum 5 MB; returns `ProductResponse`.
- `GET /api/products/{id}/image` returns image bytes with the stored content type (or `application/octet-stream`).
- `DELETE /api/products/{id}/image` returns 204.
- `POST /api/products/{id}/reserve` and `/release` consume `{ "quantity": 1 }`, but require a trusted-service internal key plus authentication. The key is private backend configuration and is never sent by the browser.
- `GET /api/products/inventory/low-stock?threshold=5` and `GET /api/products/inventory/out-of-stock` return product arrays. These routes are authenticated; the source security matcher permits product GETs only to the three known roles.

Category DTO: `{ "name": "Home", "description": "Objects for living" }`. `POST /api/categories` returns 201; `PUT /api/categories/{id}` returns `CategoryResponse` (`id`, `name`, `description`); `DELETE /api/categories/{id}` returns 204. The verified `CategoryRequest` requires a nonblank name up to 100 characters; description is optional.

Product Service errors use `ApiError`: `timestamp`, `status`, `error`, `message`, and `path`. Common statuses include 400, 404, 409, 413, and 500. Security 401/403 responses are provided by Spring Security.

## Order Service — `http://localhost:8083`

**Current security constraint:** `OrderController` has class-level `@PreAuthorize("hasRole('ADMIN')")`. This applies to every route in the controller, including routes described below as customer-specific. Therefore only `ROLE_ADMIN` can currently call any order endpoint. This frontend does not relax or work around that rule. Customer order history, cancellation, and checkout will be blocked for `ROLE_USER` until backend authorization is corrected.

### `POST /api/orders`

Consumes `OrderRequest`; requires `Idempotency-Key` header (1–100 chars) and bearer JWT. Customer ID comes from JWT `sub`; client must not send it. Request:

```json
{"items":[{"productId":7,"quantity":1}]}
```

The `items` array must be nonempty; `productId` is required and quantity must be at least 1. Returns HTTP 201 `OrderResponse`:

```json
{"id":19,"totalAmount":79.5,"status":"PLACED","createdAt":"2026-11-15T09:00:00","items":[{"productId":7,"productName":"Linen throw","unitPrice":79.5,"quantity":1,"subtotal":79.5}]}
```

Order Service loads current product data, checks availability and stock, reserves stock, computes totals, and compensates stock if order creation fails. Reusing an idempotency key with the same request returns the existing order; using it with a different request is rejected. Order exception advice returns plain-text error bodies for several validation/state errors. A 403 is expected for non-admin users under current class-level authorization.

### Other order routes

All require authentication and, because of the class-level rule, currently also `ROLE_ADMIN`.

- `GET /api/orders?page=0&size=10&sort=createdAt,desc` returns `Page<OrderResponse>` for JWT subject.
- `GET /api/orders/{id}` returns `OrderResponse`.
- `GET /api/orders/status/{status}` returns a page, where status is one of `PLACED`, `CONFIRMED`, `PROCESSING`, `SHIPPED`, `DELIVERED`, `CANCELLED`.
- `PATCH /api/orders/{id}/cancel` returns 204. Service permits cancellation only from `PLACED` and restores stock.
- `GET /api/orders/{id}/history` returns `OrderStatusHistoryResponse[]` with `id`, `previousStatus`, `newStatus`, `changedBy`, `changedAt`.
- `PATCH /api/orders/{id}/status` request is `{ "status": "CONFIRMED" }`; returns 204. Admin transitions are validated by service logic.
- Admin list/filter endpoints: `GET /api/orders/admin`, `/admin/status/{status}`, `/admin/customer/{userId}`, `/admin/date-range?startDate={ISO datetime}&endDate={ISO datetime}`, and `/admin/search` with optional `userId`, `status`, `startDate`, `endDate`. These return Spring pages of `OrderResponse`.
- `GET /api/orders/admin/{id}/history` returns the history array.

## Frontend feature boundaries

The frontend can implement catalogue, category filtering, product details, admin product/category management, image upload, and admin order views/status changes using verified DTOs. Customer checkout and order views are represented in the UI/API layer but backend class-level admin access makes them unavailable to ordinary customers. Payment processing, profile editing, analytics metrics, and product image CDN URLs are not defined by the backend contract and are not invented here. Product amount has no currency field, so UI amounts are displayed without a currency symbol.
