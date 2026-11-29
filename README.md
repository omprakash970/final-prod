# CraveDash

Spring Boot microservices behind a JWT-authenticating API Gateway.

| Component      | Port | Purpose                                             |
|----------------|------|-----------------------------------------------------|
| API Gateway    | 8080 | Single entry point, **validates JWT**, routes /api/** |
| Eureka         | 8761 | Service discovery                                   |
| Restaurant     | 8081 | Restaurants + menus                                 |
| Order          | 8082 | Orders + totals + status life-cycle                 |
| Payment        | 8083 | Payment records / status                            |
| Auth           | 8084 | Register / login / issue JWT                        |
| Delivery       | 8085 | Delivery estimation, order confirmation & tracking  |

Only the gateway (8080) may be exposed outside your machine/network. The services trust the
`X-User-*` identity headers that the gateway sets after validating the token.

## Required environment variables

| Variable                  | Used by                         | Notes |
|---------------------------|---------------------------------|-------|
| `JWT_SECRET`              | gateway, auth-service           | Same value in both, **>= 32 characters** |
| `DB_PASSWORD`             | auth, restaurant, order, payment| Neon password (rotate it - see below) |
| `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD` | auth-service | Creates the first ADMIN at startup if none exists (password >= 8 chars) |

Optional: `DB_URL`, `DB_USERNAME`, `EUREKA_SERVER_URL`, `JWT_EXPIRATION_MS` (default 3600000),
`CORS_ALLOWED_ORIGINS` (gateway), `RESTAURANT_SERVICE_URL` (order), `ORDER_SERVICE_URL` (payment).

In IntelliJ: Run configuration -> Environment variables. Example (PowerShell):

    $env:JWT_SECRET="change-me-to-a-long-random-string-of-32+chars"
    $env:DB_PASSWORD="<your neon password>"

## Start order

Eureka -> Restaurant, Order, Payment, Auth, Delivery -> API Gateway.

## Tests

`mvn test` is hermetic: tests use the `test` profile (in-memory H2, Eureka off) and do not touch Neon.

## Existing databases: money columns changed from double to numeric

New databases get `numeric` columns automatically. `ddl-auto=update` does NOT alter existing columns, so run once:

    -- restaurant_db
    ALTER TABLE menu_items  ALTER COLUMN price        TYPE numeric(10,2) USING round(price::numeric, 2);
    -- order_db
    ALTER TABLE orders      ALTER COLUMN total_amount TYPE numeric(12,2) USING round(total_amount::numeric, 2);
    ALTER TABLE order_items ALTER COLUMN unit_price   TYPE numeric(10,2) USING round(unit_price::numeric, 2);
    ALTER TABLE order_items ALTER COLUMN subtotal     TYPE numeric(12,2) USING round(subtotal::numeric, 2);
    -- payment_db
    ALTER TABLE payments    ALTER COLUMN amount       TYPE numeric(12,2) USING round(amount::numeric, 2);
"# final-prod" 
