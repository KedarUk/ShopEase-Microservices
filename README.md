# ShopEase Microservices

ShopEase is a runnable e-commerce project for hands-on microservices training. Customers can create an account, search the catalog, manage a saved cart, place orders, simulate payment and view order history.

| Component | Local port | Responsibility | Database |
| --- | --- | --- | --- |
| React storefront | 5173 | Catalog, account, cart and order screens | — |
| Spring Cloud Gateway | 8080 | Routes storefront API requests | — |
| User service | 8081 | Registration, BCrypt password hashes and JWT login | `shopease_user` |
| Product service | 8082 | Seeded catalog, search and product details | `shopease_product` |
| Order service | 8083 | Saved carts, order snapshots and customer order history | `shopease_order` |
| Payment service | 8084 | Internal simulated payments with one result per order | `shopease_payment` |

The browser talks to the gateway through Vite's same-origin proxy. The order service calls the product and payment services directly. Each service owns its PostgreSQL database and login. One local PostgreSQL server can host all four databases.

## Local setup

Install JDK 17 or newer, Maven 3.9, PostgreSQL 15 or newer with `psql`, and Node.js 22.12 or newer with npm. The Spring services bind to loopback by default.

### 1. Create the databases

From the repository root, run this once against your local PostgreSQL server. Use a PostgreSQL administrator account with permission to create roles and databases. Record the four passwords you enter. The application creates its tables at first startup.

```sh
psql -h 127.0.0.1 -U postgres -d postgres -f scripts/create-databases.sql
```

### 2. Configure the services

Set the following environment variables in the terminals that run the corresponding services. You can also set them all in a parent shell and launch the services as its child processes. Generate separate random values for the JWT secret and payment key. For example, run the following command twice.

```sh
node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
```

| Variable | Used by |
| --- | --- |
| `USER_DB_PASSWORD` | User service |
| `PRODUCT_DB_PASSWORD` | Product service |
| `ORDER_DB_PASSWORD` | Order service |
| `PAYMENT_DB_PASSWORD` | Payment service |
| `SHOPEASE_JWT_SECRET` | User and order services, same value, at least 32 UTF-8 bytes |
| `SHOPEASE_PAYMENT_KEY` | Order and payment services, same value |

To set a variable in PowerShell, use `$env:USER_DB_PASSWORD = 'your-local-password'`. In Bash or Zsh, use `export USER_DB_PASSWORD='your-local-password'`.

If your database host or roles differ, override the settings with `USER_DB_URL`, `USER_DB_USER` and the equivalent `PRODUCT_`, `ORDER_` and `PAYMENT_` variables. URLs are JDBC URLs, for example `jdbc:postgresql://127.0.0.1:5432/shopease_user`. The gateway and order service use loopback defaults for downstream services. You can override them with `USER_SERVICE_URL`, `PRODUCT_SERVICE_URL`, `ORDER_SERVICE_URL` and `PAYMENT_SERVICE_URL` as applicable.

### 3. Build and run

From the repository root:

```sh
mvn clean verify
```

Run each command in a separate terminal from the repository root. Make sure each terminal has its service's environment variables.

```sh
java -jar user-service/target/user-service-1.0.0-SNAPSHOT.jar
java -jar product-service/target/product-service-1.0.0-SNAPSHOT.jar
java -jar order-service/target/order-service-1.0.0-SNAPSHOT.jar
java -jar payment-service/target/payment-service-1.0.0-SNAPSHOT.jar
java -jar gateway/target/gateway-1.0.0-SNAPSHOT.jar
```

Start the storefront in another terminal and open [http://localhost:5173](http://localhost:5173).

```sh
cd frontend
npm ci
npm run dev
```

Register, add a product to the cart and place an order. In **Orders**, select **Simulate approval** or **Simulate decline**. A service interruption during payment leaves the order available in order history for retry. Payment is simulated and requires no card information.

## HTTP API

The gateway exposes the following paths. Protected requests use `Authorization: Bearer <token>`. Amounts are integer USD cents.

| Method and path | Authentication | Request / result |
| --- | --- | --- |
| `POST /api/auth/register` | Public | Email and password → token, HTTP 201 |
| `POST /api/auth/login` | Public | Email and password → one-hour token |
| `GET /api/products?q=search` | Public | Up to 100 matching products |
| `GET /api/products/{id}` | Public | Product details |
| `GET /api/cart` | JWT | Cart lines and total |
| `PUT /api/cart/items/{id}` | JWT | `{"quantity":2}` → updated cart |
| `DELETE /api/cart/items/{id}` | JWT | Updated cart |
| `POST /api/orders` | JWT | Creates a pending order and clears the cart |
| `GET /api/orders` | JWT | Customer order history |
| `GET /api/orders/{id}` | JWT | Customer order with status and line items |
| `PUT /api/orders/{id}/payment` | JWT | `{"outcome":"APPROVE"}` or `{"outcome":"DECLINE"}` → order |

The payment service accepts internal calls at `PUT /internal/payments/{orderId}` with a shared service key. The gateway exposes no route to this endpoint. The first stored result for an order is returned on retries. Every Java process exposes `GET /actuator/health` on its own port.

## Verification

```sh
mvn clean verify
npm --prefix frontend ci
npm --prefix frontend test
npm --prefix frontend run build
node scripts/smoke.mjs
```

Maven integration tests use isolated H2 databases in PostgreSQL mode. The smoke test requires all Java processes and the four PostgreSQL databases running. It exercises the gateway with real JWTs and service-to-service calls, creates disposable test customers and orders, and checks cart totals, both payment outcomes, retries and order ownership. To check the storefront proxy as well, set `SHOP_URL` to `http://localhost:5173` while Vite is running, then run the smoke test again.

Docker, Kubernetes, Jenkins, AWS and Terraform are reserved for the deployment training exercises.
