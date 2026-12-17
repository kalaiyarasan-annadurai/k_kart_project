# K-Kart backend local setup

## Shared development secrets

The user service signs JWTs; product and order services validate them. Set the same `APP_JWT_SECRET` (at least 32 UTF-8 bytes) in all three services. Set the same `SERVICE_API_KEY` (at least 32 UTF-8 bytes) in the product and order services for stock reservation calls. Do not commit real values. Public signup always creates customer accounts; assign administrator privileges through a controlled database migration or restricted operator workflow, never by choosing an email at registration.

Generate values in a terminal and copy each value into the relevant IDE run configurations:

```sh
openssl rand -hex 32
openssl rand -hex 32
```

The AI service listens on port `8085`. Set `GEMINI_API_KEY` only in its backend run configuration to enable live AI responses. Without it the service starts normally and returns HTTP 503 for chat requests. `GEMINI_MODEL` defaults to `gemini-3.5-flash-lite`; `PRODUCT_SERVICE_URL` defaults to `http://localhost:8082`.

The gateway is at `8080`; it logs request ID, method, sanitized path, route, status, and duration. It does not log query strings, request bodies, or auth headers. It limits login/register to 5 requests per minute per client IP and assistant chat to 10 per minute. These counters are in memory and apply per gateway process, so a multi-instance deployment needs a shared store such as Redis and a trusted-proxy IP policy.

## Service order (local Eureka mode)

Start PostgreSQL and Eureka (`8761`), then user (`8081`), product (`8082`), order (`8083`), cart (`8084`), AI assistant (`8085`), and gateway (`8080`). Frontend requests use the gateway. The assistant route is `/api/v1/assistant/chat`.

## Serverless / Cloud Run mode

To run without Eureka (such as on Google Cloud Run with Neon PostgreSQL, see `../deploy/cloud-run/README.md`), set:
- `EUREKA_ENABLED=false` on each service and `PORT` (Cloud Run injects `PORT`)
- Direct service URLs: `USER_SERVICE_URL`, `PRODUCT_SERVICE_URL`, `ORDER_SERVICE_URL` on services that call peers, plus `USER_SERVICE_URI`, `PRODUCT_SERVICE_URI`, `ORDER_SERVICE_URI`, `CART_SERVICE_URI`, `AI_ASSISTANT_SERVICE_URI` on `api-gateway`
- `CORS_ALLOWED_ORIGINS` on `api-gateway` (supports comma-separated origins)

`api-gateway` uses `server.forward-headers-strategy: framework` and `GatewayRequestControls.clientIp()` (falling back to `getHostString()` for unresolved `InetSocketAddress` objects created from `X-Forwarded-For` headers). Each service exposes `/actuator/health` for readiness checks.
