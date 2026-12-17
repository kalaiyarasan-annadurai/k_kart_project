# K-Kart: Frontend and Backend Developer Guide

This guide describes the current repository layout and the path a request takes through K-Kart. It is intended to help a developer find the right files before changing a screen, API, or business rule.

## 1. System at a glance

K-Kart is a React single-page storefront backed by Spring Boot microservices. The frontend sends API requests to one public backend entry point, the API Gateway. Eureka lets the gateway and services locate one another by service name. PostgreSQL stores catalog, customer, cart, and order data in separate databases.

```mermaid
flowchart LR
  Browser[React + TypeScript / Vite\nlocalhost:5173] -->|HTTP /api/**| Gateway[Spring Cloud Gateway\nlocalhost:8080]
  Gateway --> Eureka[Eureka discovery\nlocalhost:8761]
  Gateway --> User[User service\n8081]
  Gateway --> Product[Product service\n8082]
  Gateway --> Order[Order service\n8083]
  Gateway --> Cart[Cart service\n8084]
  Gateway --> Assistant[AI assistant service\n8085]
  User --> UserDB[(user_service_db)]
  Product --> ProductDB[(product_service_db)]
  Cart --> CartDB[(cart_service_db)]
  Order --> OrderDB[(order_service_db)]
  Cart -. product lookup .-> Product
  Order -. validate product and reserve stock .-> Product
  Assistant -. catalog candidates .-> Product
  Assistant --> Gemini[Gemini API]
```

The frontend should call the gateway, not individual service ports. Local defaults, ports, environment variables, Compose instructions, and the smoke-test command are documented in the root [README.md](README.md). Backend security and local secrets are also described in [k_kart_microservices/README.md](k_kart_microservices/README.md).

## 2. Frontend design

**Stack:** React 19, TypeScript, Vite, React Router, Material UI, and Axios. Vitest and Testing Library are configured for frontend tests.

Important entry points:

| Location | Responsibility |
| --- | --- |
| `k_kart_fe/k-kart-fe/src/main.tsx` | Mounts the React app and browser router. |
| `src/App.tsx` | Wraps routes in the app layout and wishlist provider. |
| `src/layouts/AppLayout.tsx` | Shared navigation bar, page content, and footer. |
| `src/routes/AppRoutes.tsx` | URL-to-page mapping; pages are lazy loaded. |
| `src/api/client.ts` | Shared Axios client, gateway base URL, and bearer-token interceptor. |
| `src/api/axios.ts`, `src/api/cart.ts`, `src/api/wishlist.ts` | Typed API operations and payload types. |
| `src/features/**` | Feature pages and UI grouped by products, cart, checkout, account, wishlist, and assistant. |
| `src/components/navigation/**` | Header, search, location picker, profile, wishlist, and cart navigation UI. |

The routes currently include `/`, `/products`, `/products/:id`, `/wishlist`, `/assistant`, `/cart`, `/checkout`, `/login`, `/register`, `/account`, `/orders`, `/admin/products`, and `/admin/orders`.

### Frontend request and state conventions

- Configure the gateway with `VITE_API_URL` when it is not `http://localhost:8080`.
- The Axios interceptor reads `kkart-token` from `sessionStorage` and attaches `Authorization: Bearer …` for protected calls. Login and registration and public product GET calls do not receive that header.
- The cart ID is generated once and stored in browser `localStorage` as `k-kart-cart-id`; cart requests use `/api/cart/{cartId}`. The cart service therefore keys the current cart by this opaque browser ID, rather than the authenticated account.
- Wishlist changes are shared through `WishlistContext` and the `k-kart-wishlist-updated` browser event. Cart changes use `k-kart-cart-updated`.
- Profile, cart, and order data are loaded by pages/hooks and stored in React component state. Prefer using the existing typed API modules over issuing ad hoc Axios calls in page components.

### Common frontend change path

For a product-grid change, start in `src/features/products/pages/ProductListingPage.tsx` and `ProductCard.tsx`; inspect `src/api/axios.ts` for request shape. For a new API interaction, add a typed function in the API module and call it from the owning feature. For a new page, add a lazy import and route in `src/routes/AppRoutes.tsx`; keep shared navigation or footer changes in `src/components`.

## 3. Backend services

Each backend directory is an independent Maven/Spring Boot application with its own `pom.xml`, Java source tree, configuration, and (where applicable) database. Java 21 and Spring Boot 3.5 are used in the current service POMs.

| Service | Port | Main responsibility | Storage / external dependency |
| --- | ---: | --- | --- |
| `discovery-server` | 8761 | Eureka registry; services register here. | No business database. |
| `api-gateway` | 8080 | Browser-facing routing, CORS, request logging, and rate limits. | Routes to services registered with Eureka. |
| `user-service` | 8081 | Registration/login, profile, delivery addresses, wishlist, in-app notifications. | `user_service_db`; issues JWTs. |
| `product-service` | 8082 | Public catalog search/details (sort, price, stock filters), product reviews/replies, admin catalog CRUD, and inventory reservation. | `product_service_db`; verifies buyer eligibility via `order-service`. |
| `order-service` | 8083 | Authenticated order creation, cancellation, admin order status, promo coupons, and order history. | `order_service_db`; queries/reserves/releases catalog inventory. |
| `cart-service` | 8084 | Cart read/add/update/remove/clear. | `cart_service_db`; reads product data. |
| `ai-assistant-service` | 8085 | Catalog-grounded shopping chat response. | Calls product service and Gemini; no business DB. |

Service implementation follows the usual Spring layers: controller (HTTP contract), service (business rules), repository (JPA persistence), entity/DTO (storage and API shapes), and client (service-to-service calls). For example, catalog behavior lives under `product-service/.../service` and `repository`; controllers should remain thin and delegate business logic.

### Gateway routing

The current gateway routes these path families using Eureka service IDs:

| Request path | Destination |
| --- | --- |
| `/api/v1/auth/**`, `/api/v1/users/**`, `/api/users/**` | User service |
| `/api/v1/products/**` | Product service |
| `/api/v1/orders/**` | Order service |
| `/api/cart/**` | Cart service |
| `/api/v1/assistant/**` | AI assistant service |

Add or change a publicly reachable route in `api-gateway/src/main/resources/application.yaml`. Keep the corresponding service security rules consistent; gateway routing is not a substitute for authorization at the service.

## 4. Main request flows

### Browse and search

1. A listing or home page calls the typed product API in `src/api/axios.ts`.
2. The browser calls the gateway at `/api/v1/products` or `/api/v1/products/get-home-page-products`.
3. The gateway routes to product service, which searches the product database and returns product DTOs (paged for search).
4. The frontend renders product cards and the product details page (`ProductDetailsPage.tsx` with gallery, highlights/specs, delivery summary, wishlist toggle, and `ProductReviewsSection.tsx` for verified-buyer reviews and signed-in replies). Product images are URLs held in catalog records; image hosting is not a separate backend service in this design.

### Cart and checkout

1. The frontend uses its local cart ID with `/api/cart/{cartId}` to add, change, or remove quantities.
2. Cart service uses the product client to resolve item information and persists the cart in its database.
3. Checkout requires a signed-in customer in the current UI. It submits the product IDs, quantities, and shipping-address text to `POST /api/v1/orders`.
4. Order service fetches current catalog data, verifies products and available quantities, asks product service to reserve stock using the internal service key, then stores the order and a snapshot of its items/prices.
5. The checkout UI clears the cart after order creation succeeds, then navigates to `/orders`.

The cart's local browser ID is not currently linked to the customer identity on the server. Also, cart clearing follows successful order creation from the frontend. If checkout consistency or cross-device carts are extended, move cart ownership/checkout coordination into authenticated backend operations and define rollback/idempotency behavior.

### Identity and access control

1. `POST /api/users/auth/register` or `/api/users/auth/login` is sent through the gateway to user service.
2. User service hashes passwords with BCrypt, always assigns `CUSTOMER` on public signup, and returns a signed JWT with the account identity and role claims. Administrator privileges are assigned only through a controlled database migration or operator workflow.
3. The frontend stores the JWT in `sessionStorage`; Axios sends it on protected calls.
4. User service protects profile/address/wishlist routes. Product service permits public catalog GETs and restricts product writes to `ADMIN`. Order service requires an authenticated JWT and uses its user ID claim to scope order history.
5. Product and order services validate signed JWTs using the shared `APP_JWT_SECRET`. Order-to-product stock reservation uses a separate `SERVICE_API_KEY` header.

Never put AI-provider, JWT-signing, or service-to-service secrets in frontend files. Keep them in backend run configuration/environment variables and out of git.

### Assistant

`AssistantPage.tsx` is the conversational UI. It sends product-recommendation questions to `POST /api/v1/assistant/chat`. The AI service searches a small set of catalog candidates, includes those candidates in a prompt, and asks Gemini for a recommendation grounded in that catalog. The provider key is backend-only (`GEMINI_API_KEY`).

Some account actions typed in chat are recognized in the frontend and handled through existing account/cart/order API functions. Order listing, cart review, address/profile editing, and wishlist lookup are not arbitrary tools executed by the language model. Actions that change profile/address data or place an order are presented through UI review/confirmation steps. Treat this behavior as frontend intent routing plus service APIs, not as a general autonomous agent. The current Gemini endpoint is a recommendation/chat endpoint, not an order-writing endpoint.

## 5. API map for everyday work

| Capability | Current endpoint(s) |
| --- | --- |
| Register / login | `POST /api/users/auth/register`, `POST /api/users/auth/login` (also `/api/v1/auth/...`) |
| Current profile | `GET`, `PUT /api/users/me` (also `/api/v1/users/me`) |
| Addresses | `GET`, `POST /api/v1/users/me/addresses`; `PUT`, `DELETE /api/v1/users/me/addresses/{id}` |
| Wishlist | `GET`, `POST /api/v1/users/me/wishlist`; `DELETE /api/v1/users/me/wishlist/{productId}` |
| Notifications | `GET /api/v1/users/me/notifications`; `PATCH .../notifications/{id}/read`; `POST .../notifications/read-all` |
| Product catalog | `GET /api/v1/products?q=&category=&minPrice=&maxPrice=&inStock=&sort=&direction=&page=&size=`; `GET /api/v1/products/{id}`; home list at `/get-home-page-products` |
| Product reviews | `GET /api/v1/products/{id}/reviews`; `GET .../reviews/eligibility`; `POST .../reviews` (verified buyers); `POST .../reviews/{reviewId}/replies` (signed-in users); `DELETE` owner/ADMIN; `GET /api/v1/products/reviews/mine` |
| Admin catalog | `POST`, `PUT /api/v1/products/{id}`, `DELETE /api/v1/products/{id}` (ADMIN) |
| Cart | `GET /api/cart/{cartId}`; `POST /items`; `PATCH /items/{productId}`; `DELETE /items/{productId}` or cart root |
| Orders | `POST /api/v1/orders`; `GET /api/v1/orders/mine`; `POST /api/v1/orders/{id}/cancel`; `GET/PATCH /api/v1/orders/admin/**` (ADMIN) |
| Coupons | `GET /api/v1/orders/coupons/active`; `POST /api/v1/orders/coupons/preview`; `/api/v1/orders/admin/coupons/**` (ADMIN) |
| Assistant | `POST /api/v1/assistant/chat` with `{ "message": "..." }` |

For exact request/response validation and current implementation, controllers and frontend API types are the source of truth.

## 6. Gateway controls and operational notes

The gateway logs a request ID, method, sanitized path, route, response status, and duration; it avoids request bodies and authorization headers. It applies in-memory limits to authentication and assistant routes. Since these counters are process-local, they are not shared across gateway replicas. A deployed multi-instance setup would need a shared limiter store and carefully configured trusted-proxy handling. The gateway enables `server.forward-headers-strategy: framework`, and `GatewayRequestControls.clientIp()` resolves client IPs using `InetSocketAddress.getHostString()` when `getAddress()` is `null` on forwarded proxy addresses. CORS origins default to `http://localhost:5173` and are overridden via `CORS_ALLOWED_ORIGINS`.

The local configuration uses PostgreSQL service-specific databases and Hibernate `ddl-auto: update` by default. That is a development convenience; use versioned schema migrations and explicit production settings before deployment. Do not use the bundled local credentials or fallback secrets as production security policy.

## 7. How to build and verify changes

Frontend commands from `k_kart_fe/k-kart-fe`:

```sh
npm run dev
npm run typecheck
npm run lint
npm test
npm run build
```

Backend services can be run as separate Spring Boot apps from STS or built with Maven from each module directory. Follow the service startup order in the root README so PostgreSQL and Eureka are ready before the services and gateway. For an end-to-end local smoke check, use `python3 scripts/test-local-ecommerce.py` from the project root with all required services running.

Before changing a flow, check the related frontend page and API types, the gateway route, the backend controller/service, security configuration, and relevant tests. Keep HTTP DTOs explicit, enforce authorization in backend services, and update both the API client and tests when a contract changes.

## 8. Current design boundaries to keep in mind

- The frontend is a single-page web app; it does not connect to databases directly.
- The API Gateway is the frontend's API base; services also need their own endpoint authorization.
- Cart identity is browser-local today, while orders and wishlist are account-scoped.
- The order status stored by the current flow starts at `PLACED`; this guide does not imply a carrier integration or live shipment tracking.
- Assistant language generation is limited to catalog-grounded recommendations. Account workflows are separately implemented as frontend intents calling regular services.
- User profiles currently expose profile fields, addresses, wishlist, cart summary, orders, active coupons, submitted product reviews, and in-app notifications. Saved UPI/payment instruments and gift cards are not represented as backend services in the current implementation.

## 9. Serverless cloud deployment (Cloud Run + Firebase Hosting + Neon)

- **Backend (Cloud Run):** Services bind `${PORT}`, expose `/actuator/health`, ignore build/git noise via `.gcloudignore`, and disable Eureka (`EUREKA_ENABLED=false`) when `*_SERVICE_URI` (on `api-gateway`) and `*_SERVICE_URL` (for Feign/`RestClient` peer calls) are provided directly. Deployment automation lives in `deploy/cloud-run/deploy.sh` and `deploy/cloud-run/env.cloudrun.example` (documented in `deploy/cloud-run/README.md`).
- **Frontend (Firebase Hosting):** `k_kart_fe/k-kart-fe/firebase.json` and `.firebaserc` host the Vite production bundle built with `VITE_API_URL` pointing to the deployed Cloud Run `api-gateway` URL and SPA rewrites to `/index.html`.
- **Database (Neon PostgreSQL):** `neon.ts` and `package.json` link the workspace to Neon with four service databases (`user_service_db`, `product_service_db`, `order_service_db`, `cart_service_db`). Initial catalog data is seeded from `scripts/import-latest-smartphones.sql`; admin accounts are promoted in `user_accounts` (`role = 'ADMIN'`).
