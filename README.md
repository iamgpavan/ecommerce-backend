# E-commerce Backend: Spring Boot Microservices

[![CI](https://github.com/iamgpavan/ecommerce-backend/actions/workflows/ci.yml/badge.svg)](https://github.com/iamgpavan/ecommerce-backend/actions/workflows/ci.yml)

The backend of an online store, built as seven Spring Boot services. It covers the full
shopping flow: customers sign up, browse and search the catalogue, fill a cart, check out and
pay through Razorpay or Stripe, and get emails at each step. Admins manage the catalogue.

Behind that flow, the services:

- use JWTs signed with RS256, published as a JWKS key set and checked at the gateway and in
  every service;
- run checkout as a **saga**: stock is reserved, the order is created and the payment link is
  requested; if a later step fails, the earlier ones are undone;
- publish events to Kafka through a **transactional outbox**, so an order change and its event are
  never out of step, and consumers de-duplicate so a redelivered event is applied once;
- cache products in **Redis** and search through a **MySQL FULLTEXT** index (measured: 2.6× and
  2.1× higher throughput, see [benchmarks](benchmarks/README.md));
- rate-limit requests at the gateway, sending callers over the limit away before they reach a
  service.

![Architecture](docs/images/architecture.svg)

## Services

| Service | Port | Responsibility | Storage |
|---------|------|----------------|---------|
| `api-gateway` | 8080 | Single entry point: routes `/api/**`, checks tokens, Redis rate limiting, request ids, CORS | Redis |
| `service-registry` | 8761 | Eureka: services register and find each other by name | – |
| `user-service` | 8081 | Signup, login, refresh-token rotation, roles, JWKS endpoint | MySQL `user_db` |
| `product-service` | 8082 | Catalogue, categories, search, stock reservation | MySQL `product_db`, Redis cache |
| `order-service` | 8083 | Cart, checkout saga, order lifecycle, payment-window expiry | MySQL `order_db` |
| `payment-service` | 8084 | Payment links (Razorpay / Stripe / mock), signed webhooks | MySQL `payment_db` |
| `notification-service` | 8085 | Emails for signup and order events; retries and dead-letter topic | Redis (de-duplication) |

Kafka topics: `user-events`, `order-events`, `payment-events` (and `*.DLT` for failed messages).

## Tech stack

Java 21 · Spring Boot 3.3 · Spring Cloud 2023 (Gateway, Netflix Eureka, LoadBalancer) ·
Spring Security OAuth2 Resource Server · Spring Data JPA / Hibernate 6 · Flyway · MySQL 8.4 ·
Redis 7.4 · Apache Kafka 3.8 (KRaft) · JUnit 5, Mockito, MockMvc · Docker, Docker Compose ·
GitHub Actions

## Run it

**Needs:** Docker with Compose. To build and test outside Docker: JDK 21 (the Maven wrapper
downloads Maven).

```bash
git clone https://github.com/iamgpavan/ecommerce-backend.git
cd ecommerce-backend

# everything: MySQL, Redis, Kafka, Mailpit and the seven services
docker compose --profile app up -d --build

# wait until all containers are healthy, then run the end-to-end check
docker compose --profile app ps
./scripts/e2e-smoke.sh
```

The smoke test signs up a user, checks out twice through the gateway, pays one order and fails
the other through the mock payment page, then checks stock and emails:

```
== Checkout #1 (will be paid)
order 3 PENDING_PAYMENT total 1198.0
stock reserved: 76
== Pay through the mock gateway
order 3 is PAID
== Checkout #2 (payment fails)
order 4 is PAYMENT_FAILED and its stock was released: 76
== Emails sent to e2e-...@example.com
 - Welcome to the store, E2E Tester!
 - Order #3 received
 - Order #3 confirmed
 - Order #4 received
 - Order #4 cancelled
E2E OK
```

| What | Where |
|------|-------|
| API (through the gateway) | http://localhost:8080/api/... |
| Swagger UI of a service | http://localhost:8081/swagger-ui.html (8082, 8083, 8084 likewise) |
| Eureka dashboard | http://localhost:8761 |
| Emails sent (Mailpit) | http://localhost:8025 |
| Admin login (local only) | `admin@shop.local` / `Admin@12345` (set `ADMIN_EMAIL`, `ADMIN_PASSWORD`) |

If a local Redis already uses port 6379, start with `REDIS_HOST_PORT=6380 docker compose ...`.

### Run a service from the IDE

```bash
docker compose up -d          # infrastructure only
./mvnw -pl user-service spring-boot:run
```

Each service reads `localhost` defaults from its `application.yml`. Every setting can be
overridden with an environment variable (`DB_URL`, `KAFKA_BOOTSTRAP_SERVERS`, `JWK_SET_URI`, ...).

### Tests

```bash
./mvnw verify      # 50 tests across the services
```

Tests use JUnit 5 and Mockito for units, MockMvc for controllers and security, and an in-memory
database for repository and transaction behaviour (for example: stock reservation is
all-or-nothing, a reused refresh token ends every session, payment webhooks are applied once).

## API overview

All paths go through the gateway at `http://localhost:8080`.

| Method | Path | Who | Purpose |
|--------|------|-----|---------|
| POST | `/api/auth/signup` | anyone | Create a customer account |
| POST | `/api/auth/login` | anyone | Access token (15 min) and refresh token |
| POST | `/api/auth/refresh` | anyone | Rotate the refresh token, get a new access token |
| POST | `/api/auth/logout` | anyone | Revoke a refresh token |
| GET | `/api/users/me` | customer | Own profile |
| PUT | `/api/users/{id}/roles` | admin | Change roles |
| GET | `/api/products?page=&size=&sort=` | anyone | Paged catalogue |
| GET | `/api/products/search?q=&category=&minPrice=&maxPrice=` | anyone | Search and filter |
| GET | `/api/products/{id}` | anyone | Product details (cached) |
| POST / PUT / DELETE | `/api/products[/{id}]` | admin | Manage products |
| GET / POST | `/api/categories` | anyone / admin | List or create categories |
| GET | `/api/cart` | customer | Cart with live prices |
| POST | `/api/cart/items` | customer | Add `{productId, quantity}` |
| PUT / DELETE | `/api/cart/items/{productId}` | customer | Change quantity or remove |
| POST | `/api/orders/checkout` | customer | Place the order; returns a payment link |
| GET | `/api/orders`, `/api/orders/{id}` | customer | Own orders |
| POST | `/api/orders/{id}/cancel` | customer | Cancel an unpaid order |
| GET | `/api/payments/order/{orderId}` | customer | Payment status |
| POST | `/api/payments/webhook/{razorpay\|stripe}` | provider | Signed payment notifications |

Errors use RFC 7807 problem details, for example
`{"status":409,"detail":"Insufficient stock for product: 16"}`.

## Design notes

- **Database per service.** Each service owns one MySQL schema and its own database user.
  No service reads another service's tables; ids that cross services are plain columns.
- **Authentication.** `user-service` signs access tokens with an RSA private key and publishes the
  public key at `/.well-known/jwks.json`. The gateway and the services verify tokens locally, with
  no call to `user-service` per request. Refresh tokens are random, stored only as SHA-256 hashes,
  and rotated on every use. If a revoked token is presented again, it was probably stolen, so all
  of that user's sessions are ended.
- **Checkout saga.** order-service reserves stock synchronously (one atomic
  `UPDATE ... WHERE stock >= qty` per item, in one transaction), saves the order and asks
  payment-service for a link. A failure later on cancels the order, and the `ORDER_CANCELLED` event
  makes product-service release the stock. Unpaid orders expire after 30 minutes.
  ![Checkout](docs/images/seq-checkout.svg)
- **Outbox and idempotency.** Order and payment events are written to an `outbox_events` table in
  the same transaction as the change. A scheduled relay publishes them to Kafka (`SKIP LOCKED` lets
  several instances share the work). Consumers de-duplicate: product-service keeps applied event
  ids, notification-service uses Redis `SET NX`, and order/payment status changes only move forward.
- **Payments.** `PaymentGateway` is a Strategy interface with Razorpay, Stripe and mock
  implementations. Webhooks are verified with HMAC-SHA256 over the raw body, compared in constant
  time; Stripe's timestamp is also checked to block replays. Payment creation is only on an
  internal path, so a customer cannot choose the amount.
- **Internal endpoints.** `/internal/**` (stock and payment creation) is never routed by the
  gateway. In production these would also be closed off at the network level (security groups),
  as described in the report.

## Repository layout

```
├── api-gateway/            Spring Cloud Gateway
├── service-registry/       Eureka server
├── user-service/           auth, users, roles
├── product-service/        catalogue, search, inventory (started from the class FakeStore exercise)
├── order-service/          cart, checkout, orders, outbox
├── payment-service/        payment gateways, webhooks, outbox
├── notification-service/   email notifications
├── infra/mysql/            schema and user creation for local MySQL
├── benchmarks/             load-test scripts, raw results and write-up
├── scripts/e2e-smoke.sh    end-to-end test through the gateway
├── docs/
│   ├── diagrams/           diagram generator (Python, standard library only)
│   ├── images/             generated SVG diagrams
│   └── report/             project report (source and PDF)
├── docker-compose.yml      infrastructure + "app" profile for all services
├── Dockerfile              one multi-stage build for any service (MODULE build arg)
└── .github/workflows/ci.yml
```

## Configuration for real payments

| Variable | Used by | Meaning |
|----------|---------|---------|
| `PAYMENT_GATEWAY` | payment-service | `mock` (default), `razorpay` or `stripe` |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | payment-service | Razorpay test or live keys |
| `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` | payment-service | Stripe keys |
| `PUBLIC_BASE_URL`, `PAYMENT_CALLBACK_URL` | payment-service | Public URL of the gateway; storefront page after payment |
| `JWT_PRIVATE_KEY`, `JWT_PUBLIC_KEY` | user-service | PEM key pair. Without them a temporary key is generated at start-up (development only) |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` | notification-service | Mail server |

## Deployment

The services ship as container images (`Dockerfile`). CI builds and tests every push and builds
all seven images. The report describes the target AWS set-up: an Application Load Balancer in
public subnets, the services on Elastic Beanstalk or ECS in private subnets across two
Availability Zones, RDS MySQL Multi-AZ, ElastiCache Redis and Amazon MSK in data subnets, with
security groups that only allow traffic from the tier in front.

![AWS](docs/images/aws-deployment.svg)
