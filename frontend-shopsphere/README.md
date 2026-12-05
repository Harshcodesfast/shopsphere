# ShopSphere frontend

A React 19, TypeScript, and Vite storefront for the existing ShopSphere microservices. All frontend project files are contained in `frontend-shopsphere/`; backend code is unchanged.

## Run locally

Start the backend services on their configured local ports, then from this folder:

```sh
npm install
npm run dev
```

Open the local URL printed by Vite. Development requests use Vite proxy paths in `.env.example`:

- `/user-api` → `http://localhost:8081`
- `/product-api` → `http://localhost:8082`
- `/order-api` → `http://localhost:8083`

This proxy keeps API calls same-origin during development. The Google OAuth button starts the flow against the User Service's direct URL, controlled by `VITE_USER_API_URL_DIRECT`. For a deployed SPA, configure the three service URLs and matching backend CORS rules, or place a reverse proxy in front of the services. The current backend has no application CORS configuration.

## Frontend structure

- `src/services/` — typed Axios clients and verified service adapters
- `src/types/` — DTO and page response types derived from Java DTOs
- `src/features/` — Redux Toolkit auth and locally persisted cart state
- `src/pages/` — storefront, login/register, product details, account, orders, admin
- `src/components/` — authenticated product image component and Radix dialog primitive
- `src/schemas/` — React Hook Form and Zod validation
- `docs/API_CONTRACT.md` — source-verified endpoints, DTOs, auth, roles, and backend limitations

TanStack Query owns API loading, caching, and invalidation; React Router handles page routes. Tailwind is configured, while the storefront uses its own responsive styles. Framer Motion animates the storefront entrance. Radix Dialog provides accessible admin edit dialogs. Recharts is intentionally omitted because the backend exposes no analytics metrics.

## Pages and features

- `/` — premium responsive storefront, product catalogue, category/name/brand/availability filters, pageable/sortable catalogue, and product cards
- `/product/:id` — product details, authenticated backend image retrieval, availability/stock, quantity selection, add-to-cart
- `/login` — validated login and registration plus Google OAuth launch
- `/account` — authenticated `/api/users/me` profile display and refresh-token logout; no profile editor
- `/orders` — order list, item details, and status history where the backend permits access
- `/admin` — role-gated product/category/order tools, image upload/removal, pagination, and allowed order status transitions
- Persistent cart with refreshed product/stock checks at checkout and an `Idempotency-Key` per order submission

All product amounts are shown without a currency symbol because `ProductResponse` does not define a currency. No mock products, order data, or payment flows are included.

## Backend endpoints consumed

- **User Service**: `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `GET /api/users/me`; OAuth launch `/oauth2/authorization/google`
- **Product Service**: `GET /api/products/paginated`, `GET /api/products/{id}`, `GET /api/products/search`, `GET /api/products/brand/{brand}`, `GET /api/products/available`, `GET /api/products/{id}/image`, `GET /api/categories`, product `POST`/`PUT`/`DELETE`, product image `POST`/`DELETE`, category `POST`/`PUT`/`DELETE`
- **Order Service**: `POST /api/orders`, customer `GET /api/orders` and history routes, admin `GET /api/orders/admin`, `GET /api/orders/admin/{id}/history`, and `PATCH /api/orders/{id}/status`

The product image upload field is exactly `image`; supported formats are JPEG, PNG, and WebP, up to 5 MB. Inventory reserve/release APIs and internal API keys are never exposed to the browser.

## Known integration limits

- **Customer order access is blocked by the backend.** `OrderController` has class-level `@PreAuthorize("hasRole('ADMIN')")`, which blocks every route for regular customers, including checkout, history, and cancellation. The frontend reports the 403 and keeps the cart. The same checkout works only with an admin token.
- **Google token handoff is incomplete in the backend.** Google login succeeds and the handler returns the app's access/refresh token JSON directly as the callback page. It does not redirect to the SPA, set cookies, or `postMessage` tokens to the opener. The UI launches OAuth and documents this; email/password authentication works normally.
- **Category write authorization is missing in Product Service.** Category routes fall through to authenticated-only security. The frontend exposes those controls only inside the ROLE_ADMIN admin UI; the backend does not enforce that role for category writes.
- No payment, shipping, profile editing, customer-support dashboard, or real analytics endpoints were found. Those capabilities are not simulated.

## Verification

`npm run build` runs strict TypeScript project compilation followed by the Vite production build. The current build has passed. This verifies compilation and bundling only; the browser has not been connected to running services, so backend integration is code-level and not browser-tested.
