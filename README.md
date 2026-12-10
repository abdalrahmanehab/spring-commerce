<h1>Spring Commerce</h1>

<p>A modular e-commerce REST API built with Java 21 and Spring Boot 4.</p>

<p>
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white">
  <img alt="Spring Boot 4.1.1" src="https://img.shields.io/badge/Spring_Boot-4.1.1-6DB33F?style=flat-square&logo=springboot&logoColor=white">
  <img alt="Spring Security" src="https://img.shields.io/badge/Spring_Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white">
  <img alt="JWT" src="https://img.shields.io/badge/JWT-000000?style=flat-square&logo=jsonwebtokens&logoColor=white">
  <img alt="PostgreSQL 16" src="https://img.shields.io/badge/PostgreSQL-16-4169E1?style=flat-square&logo=postgresql&logoColor=white">
  <img alt="Liquibase" src="https://img.shields.io/badge/Liquibase-2962FF?style=flat-square&logo=liquibase&logoColor=white">
  <img alt="QueryDSL 5.1" src="https://img.shields.io/badge/QueryDSL-5.1-007ACC?style=flat-square">
  <img alt="Maven" src="https://img.shields.io/badge/Maven-C71A36?style=flat-square&logo=apachemaven&logoColor=white">
</p>

Spring Commerce is the backend of an online store: a product catalog with stock, a per-customer cart, transactional checkout, an order lifecycle, and role-based access for admins and customers.

It focuses on the parts of commerce that break under real traffic rather than on CRUD: keeping stock correct when several customers buy the last item at once, keeping order history stable when prices change later, and keeping one customer's cart and orders out of another customer's reach.

Scope is deliberately narrow: no payment provider, shipping, email, message broker, microservices or frontend, and Docker Compose runs the database only.

## Project structure

A package-by-feature modular monolith: one Spring Boot service where each business module owns its controller, service, repository, entities and DTOs.

```
src/main/java/com/abdalrahman/springcommerce/
├── auth/          # login, token issuance
├── user/          # accounts, roles
├── product/       # catalog, stock, QueryDSL filtering
├── cart/          # cart and cart items
├── order/         # checkout, order items, status machine
├── security/      # JWT filter, service, current user, security errors
└── shared/        # error models and handlers, mappers, paging, sort validator
src/main/resources/
├── application*.properties
├── validations.properties        # validation messages, resolved through the message source
└── db/changelog/                 # Liquibase changelogs
src/test/java/com/abdalrahman/springcommerce/
└── SpringCommerceApplicationTests.java
docs/
└── erd.png
postman/
└── spring-commerce.postman_collection.json
```

## Architecture

A request follows the same path through the application, regardless of which module handles it:

```mermaid
flowchart TD
    A["HTTP /commerce/api/v1/**"] --> B["JwtAuthenticationFilter<br/>reads the bearer token, reloads the user and its authorities"]
    B --> C["SecurityFilterChain<br/>path and method rules: public, authenticated, ADMIN"]
    C --> D["Controller<br/>@Valid request DTO to service to response DTO"]
    D --> E["Service<br/>business rules, ownership checks, @Transactional boundaries"]
    E --> F["Spring Data JPA / QueryDSL"]
    F --> G[("PostgreSQL<br/>schema owned by Liquibase")]
    D -.exceptions.-> H["@RestControllerAdvice<br/>maps every exception to the shared error envelope"]
```

| Module | Responsibility | Rules it owns |
| :--- | :--- | :--- |
| `auth` | Registration and login | Registration always creates a `CUSTOMER`; login issues a stateless JWT |
| `user` | Customer and admin accounts | Admin-only listing and deletion, `GET /users/me` for self-service |
| `product` | Catalog and stock | Unique SKU, price and quantity validation, dynamic filtering, sort whitelist |
| `cart` | Per-customer basket | One cart per user, quantity merge, stock check on every change, totals computed from the catalog |
| `order` | Checkout and lifecycle | Atomic stock reservation, price snapshots, validated status transitions, stock restore on cancellation |
| `security` | JWT, roles, current user | Token parsing, role mapping, owner-or-admin checks |
| `shared` | Errors, paging, mapping, sorting | One error envelope, one page envelope, one sort whitelist |

**Module boundaries.** Modules talk to each other through service interfaces, never through each other's repositories, and `cart` and `order` reference users and products by id rather than holding entity references. The boundaries are a convention enforced in review, not by tooling.

**Who the caller is.** Customer endpoints never take a userId from the URL. CurrentUser resolves the caller from the JWT on every request, and order reads go through an owner-or-admin check (only admin endpoints like /orders/user/{userId} accept a target user id).

## Domain model

![Database ERD](docs/erd.png)

| Table | Holds | Notable constraints |
| :--- | :--- | :--- |
| `users` | Account, BCrypt password hash, role | Unique email |
| `products` | Catalog entry, stock, `version` | Unique SKU, `price DECIMAL(10,2)`, optimistic-lock `version` |
| `carts` | One cart per customer | `user_id` unique, cascade delete with the user |
| `cart_items` | Product, quantity | One row per product per cart, cascade delete with the cart |
| `orders` | Owner, status, `total_price`, `version` | `version` for concurrent status changes |
| `order_items` | Product id, product name, quantity, `price_at_purchase` | Immutable history, survives catalog edits |

Two details matter more than the columns:

- **The cart stores no prices.** Cart totals are computed from the catalog on every read, so a cart always reflects current prices.
- **The order stores its own copy of the facts.** `order_items` keeps `product_name` and `price_at_purchase`, so editing or repricing a product never rewrites history.

## Correctness under concurrency

This is the part of the project with the most thought in it.

- **Checkout is one transaction.** `POST /orders` reads the cart, decrements stock for every item, writes the order with price snapshots, and clears the cart. If any step fails, the whole thing rolls back and the customer is left with an untouched cart.
- **Overselling is blocked twice.** The service checks stock before decrementing, and `Product` carries a `@Version` column, so two transactions that read the same stock row cannot both commit. The loser gets `409` with code `4003` instead of a silent overwrite.
- **Order status changes are guarded the same way.** `Order` also carries `@Version`, so a cancellation and a shipment racing on the same order cannot both succeed.
- **Transitions are explicit.** `PENDING → CONFIRMED | CANCELLED`, `CONFIRMED → SHIPPED | CANCELLED`, `SHIPPED → DELIVERED`. `DELIVERED` and `CANCELLED` are terminal. Anything else is rejected with `409` and code `3001`.
- **Cancellation returns the stock** for every item in the order, in the same transaction as the status change.
- **The database is the last line of defense.** Unique email, unique SKU, one cart per user and one row per product per cart are enforced by constraints, not only by service checks.
- **Cart quantities are bounded per request** (1 to 1000) so a single call cannot create an absurd line item.

**Not yet covered by automated tests:** the optimistic-locking behaviour and the state machine are verified by hand, including a manual run of 15 concurrent checkouts against a product with one unit left, which produced exactly one order and no negative stock. Concurrency tests are on the roadmap; until they exist, treat that evidence as manual.

## Getting started

### Prerequisites

- JDK 21 or newer
- Docker with Compose (for PostgreSQL only)

### 1. Clone

```bash
git clone https://github.com/abdalrahmanehab/spring-commerce.git
cd spring-commerce
```

### 2. Set the JWT secret

`JWT_SECRET` has no default, and the application will not start without it.

```bash
echo "JWT_SECRET=$(openssl rand -base64 32)" > .env
```

`.env` is git-ignored. Load it into your shell before starting the application, or paste the value into your IDE run configuration:

```bash
export JWT_SECRET=$(cut -d= -f2- .env)
```

### 3. Start PostgreSQL

```bash
docker compose up -d
```

The container publishes PostgreSQL on host port `5433`, deliberately, so it cannot collide with a local installation on `5432`. Liquibase creates the schema on first start.

### 4. Run

```bash
bash mvnw spring-boot:run
```

`bash mvnw` works even when the wrapper is not marked executable. On Windows use `mvnw.cmd`. The API is served at `http://localhost:8080/commerce`.

### Admin access

Registration always creates `CUSTOMER` accounts and there is no seeded admin. To exercise the admin endpoints locally, register an account and promote it:

```bash
docker exec -it springcommerce-db psql -U postgres -d springcommerce \
  -c "UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';"
```

Log in after promoting, so the token and the reloaded authorities carry `ADMIN`. A seeded admin account is on the roadmap, so this manual step disappears soon.

## Configuration

Everything below has a working default for local development except `JWT_SECRET`.

| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `JWT_SECRET` | none (required) | HMAC key for signing tokens; use a 256-bit base64 value |
| `DB_URL` | `jdbc:postgresql://localhost:5433/springcommerce` | JDBC URL |
| `DB_USERNAME` | `postgres` | Database user |
| `DB_PASSWORD` | `postgrespassword` | Database password, matches the Compose service |

Other settings that matter when reading the code:

| Property | Value | Why |
| :--- | :--- | :--- |
| `server.servlet.context-path` | `/commerce` | Every path in this README is relative to it |
| `app.security.jwt.expiration` | `86400000` | 24 hour tokens |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Hibernate never changes the schema; Liquibase owns it |

Profiles `local` (default), `dev`, and `test` change logging levels only, while `prod` also disables Swagger UI and `/v3/api-docs`. Activate one with `-Dspring-boot.run.profiles=<profile>` or `SPRING_PROFILES_ACTIVE`.

## API reference

**Interactive docs.** With the app running, open Swagger UI at `http://localhost:8080/commerce/swagger-ui.html` and the raw spec at `http://localhost:8080/commerce/v3/api-docs`. Click **Authorize** and paste the token from `/auth/login` to call protected endpoints. Swagger is disabled under the `prod` profile.

Base URL: `http://localhost:8080/commerce/api/v1`

For Postman testing, import `postman/spring-commerce.postman_collection.json` and configure the `baseUrl`, `token`, and `adminToken` variables.

All protected endpoints expect `Authorization: Bearer <token>`. Errors use one envelope everywhere (see [Errors](#errors)).

### Auth

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/auth/register` | Public | Register a customer account (role is always `CUSTOMER`) |
| `POST` | `/auth/login` | Public | Authenticate and receive a JWT (24h) |

### Users

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/users/me` | Authenticated | The caller's profile |
| `GET` | `/users` | Admin | All users, paginated |
| `GET` | `/users/{id}` | Admin | One user |
| `DELETE` | `/users/{id}` | Admin | Delete a user |

### Products

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/products` | Public | Paged catalog with optional `brand`, `minPrice`, `maxPrice` |
| `GET` | `/products/id/{id}` | Public | One product |
| `GET` | `/products/sku/{sku}` | Public | One product by SKU |
| `POST` | `/products` | Admin | Create a product |
| `PUT` | `/products/{id}` | Admin | Replace a product |
| `DELETE` | `/products/{id}` | Admin | Delete a product |
| `DELETE` | `/products` | Admin | Delete every product (destructive, meant for local resets) |

Filtering is built with QueryDSL: `brand` matches case-insensitively, `minPrice` and `maxPrice` are inclusive, and any combination of them is optional.

### Cart

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/carts` | Authenticated | The caller's cart with live totals |
| `POST` | `/carts/items` | Authenticated | Add a product (quantity 1 to 1000 per call, merges with an existing line) |
| `PUT` | `/carts/items/{productId}` | Authenticated | Set the quantity of a line |
| `DELETE` | `/carts/items/{productId}` | Authenticated | Remove a line |
| `DELETE` | `/carts` | Authenticated | Empty the cart |

### Orders

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/orders` | Authenticated | Check out the current cart |
| `GET` | `/orders` | Authenticated | The caller's orders, paginated |
| `GET` | `/orders/{orderId}` | Owner or admin | One order |
| `GET` | `/orders/user/{userId}` | Admin | Orders for a specific customer |
| `GET` | `/orders/all` | Admin | Every order, paginated |
| `PATCH` | `/orders/{orderId}/status` | Admin | Change status, including cancellation |

### Pagination and sorting

Paginated endpoints accept `page`, `size` and `sort`. Pages are zero-based, the default size is 10, and the maximum is 50.

- Default sort: `createdAt,desc`.
- Products accept `sort=id|price|name|createdAt`.
- Users and orders accept `sort=id|createdAt`.
- Any other field is rejected with `400` and code `1006` instead of reaching the persistence layer.

Every paginated response uses the same envelope:

```json
{
  "content": [ ],
  "page": 0,
  "size": 10,
  "totalElements": 42,
  "totalPages": 5,
  "last": false
}
```

### Errors

Every handled failure, whether it comes from validation, a domain rule, the security filter chain or a bad JSON body, returns the same shape:

```json
{
  "code": 2003,
  "timestamp": "2026-12-10T18:11:25.288Z",
  "body": {
    "message": "InsufficientStockError",
    "description": "Insufficient stock for product with ID: 42"
  }
}
```

`body` is a single object for most errors and an array of `{ "message": <field>, "description": <reason> }` for field validation, where `message` names the offending field.

| Code | HTTP | Meaning |
| :--- | :--- | :--- |
| `1001` | 400 | Request body failed validation (one entry per field) |
| `1002` | 400 | Path or query parameter failed validation |
| `1004` | 404 | Resource not found |
| `1005` | 400 | Malformed JSON or an invalid enum value |
| `1006` | 400 | Sort field not in the whitelist |
| `2001` | 409 | SKU already exists |
| `2002` | 409 | Email already registered |
| `2003` | 409 | Not enough stock for the requested quantity |
| `3001` | 409 | Order status transition not allowed |
| `3002` | 400 | Checkout attempted with an empty cart |
| `4003` | 409 | Concurrent update detected (optimistic lock), retry |
| `4010` | 401 | Missing or invalid token |
| `4011` | 401 | Wrong email or password |
| `4030` | 403 | Authenticated but not allowed (role or ownership) |

## Testing

```bash
bash mvnw test
```

The suite currently contains a single Spring Boot context-load test, and it needs the same prerequisites as running the application: PostgreSQL up and `JWT_SECRET` set. It proves the context wires, nothing more.

Testing is the largest gap in this project and the next thing on the roadmap: Mockito unit tests around the services, MockMvc tests for the security and validation rules, and Testcontainers integration tests, including a concurrency test that fires parallel checkouts at a product with one unit left and asserts exactly one order and no negative stock.

## Design decisions and tradeoffs

| Decision | Why | What it costs |
| :--- | :--- | :--- |
| Modular monolith instead of microservices | One deployable, one database, no distributed transactions to reason about at this size | Module boundaries are conventions, not enforced at compile time |
| Snapshot prices on order items | Order history must never change when the catalog does | Slightly denormalized data |
| Optimistic locking instead of pessimistic | No long-held row locks, and conflicts surface as a clear `409` | Clients must retry on `4003` |
| Stock changes only through `ProductService` | One place where inventory rules live | Every future caller has to go through it |
| JWT carries identity, not authority | The filter reloads the user and roles from the database each request, so a role change takes effect immediately | One extra query per authenticated request |
| Whitelisted sort fields | Prevents clients from sorting on arbitrary entity properties | New sortable fields need a one-line change |
| Liquibase instead of `ddl-auto` | Migrations are reviewable and replayable | More files to maintain per change |
| Uniform error envelope with numeric codes | Clients branch on a stable code, not on a message string | One extra mapping layer |
| Ownership checks in the controller layer | `CurrentUser` makes the check impossible to forget on a new endpoint | Services stay unaware of the caller |

## Roadmap

- [x] Product, user, cart and order modules
- [x] JWT authentication and role-based authorization
- [x] Transactional checkout, optimistic locking, order state machine
- [x] Pagination, sort validation, QueryDSL product filtering
- [x] OpenAPI / Swagger documentation with JWT authorization
- [ ] Unit, MockMvc and Testcontainers tests, including the overselling concurrency test
- [ ] GitHub Actions CI running the test suite on every pull request
- [ ] Dockerfile and a Compose stack that runs the API alongside PostgreSQL
- [ ] Idempotent checkout so a retried request cannot create a second order