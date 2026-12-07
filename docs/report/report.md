%% Source of the project report. Build with: python3 docs/report/build.py
%% Markup: # chapter, ## section, ### subsection, - bullets, 1. numbered, ``` code,
%% @fig name | caption, @figL (landscape page), @table caption | col weights + "| a | b |" rows,
%% **bold**, *italic*, `mono`. Personal details come from details.json.

@first Applied Software Project Report
@titlemid E-commerce Backend: A Microservices Platform for Online Retail
@space 2
@center By
@titlemid {NAME}
@space 2
@center A Master’s Project Report submitted to Scaler Neovarsity - Woolf in partial fulfillment of the requirements for the degree of Master of Science in Computer Science
@space 1
@center {MONTH}
@space 2
@center Scaler Mentee Email ID : {EMAIL}
@center Thesis Supervisor : Naman Bhalla
@center Date of Submission : {SUBMISSION_DATE}

@chapter0 Certification

I confirm that I have overseen / reviewed this applied project and, in my judgment, it adheres to the appropriate standards of academic presentation. I believe it satisfactorily meets the criteria, in terms of both quality and breadth, to serve as an applied project report for the attainment of Master of Science in Computer Science degree. This applied project report has been submitted to Woolf and is deemed sufficient to fulfill the prerequisites for the Master of Science in Computer Science degree.

@space 6
@center **Naman Bhalla**
@center …………………
@center Project Guide / Supervisor

@chapter0 Declaration

I confirm that this project report, submitted to fulfill the requirements for the Master of Science in Computer Science degree, completed by me from {MODULE_START} to {MODULE_END}, is the result of my own individual endeavor. The Project has been made on my own under the guidance of my supervisor with proper acknowledgement and without plagiarism. Any contributions from external sources or individuals, including the use of AI tools, are appropriately acknowledged through citation. By making this declaration, I acknowledge that any violation of this statement constitutes academic misconduct. I understand that such misconduct may lead to expulsion from the program and/or disqualification from receiving the degree.

@space 6
@center {NAME}
@space 2
@center <<Signature of the Candidate>>          Date: {SIGN_DATE}

@chapter0 Acknowledgment

I am grateful to my family for their patience and support during the many evenings and weekends that went into this programme and this project. I thank the instructors and mentors at Scaler for the classes on low-level design, databases, system design and Spring Boot that this project builds on, and in particular my supervisor, Naman Bhalla, whose backend-project classes introduced the product-service exercise that grew into this system. I also thank my fellow learners for the discussions and code reviews that sharpened many of the ideas here, and Woolf for making the degree possible.

**Use of AI tools.** In line with the declaration, I acknowledge that an AI coding assistant (Claude, by Anthropic) was used during this project to help draft code, tests, diagrams and parts of the text of this report. I reviewed and tested this work, I ran the system end to end, and every measurement reported here comes from runs on my own machine; the raw results are committed in the repository. Other sources consulted are listed in the References.

@toc

@lot

@lof

@chapter0 Abstract

Online retail depends on a small number of backend capabilities that must work together reliably: customer accounts, a product catalogue with search, a shopping cart, a checkout that never sells stock it does not have, payments through external providers, and timely notifications. This project designs, builds and measures such a backend as a set of seven Spring Boot microservices: an API gateway, a service registry, and user, product, order, payment and notification services. Each service owns its own MySQL schema, and the services communicate through REST calls for requests that need an immediate answer and through Apache Kafka events for everything that can happen later.

The work focuses on the problems that make e-commerce backends hard rather than on screens. Checkout is implemented as a saga: stock is reserved atomically, the order is saved together with its event using the transactional-outbox pattern, and a payment link is created through a pluggable gateway (Razorpay, Stripe or a mock). Any failure is compensated by releasing the stock. Security uses RS256-signed JSON Web Tokens that every service verifies locally, refresh-token rotation with reuse detection, and HMAC-verified payment webhooks.

Performance was measured on 100,000 products with ApacheBench, comparing three rounds before and after optimisation. Adding a Redis cache to product reads raised throughput 2.6 times and cut 95th-percentile latency from 42 ms to 15 ms. Replacing LIKE search with a MySQL FULLTEXT index doubled search throughput, and the database query itself became 16 times faster. A composite index made the category filter query ten times cheaper in the database but did not change end-to-end speed, a result the report explains rather than hides.

The system runs with one Docker Compose command, is tested by 50 automated tests and an end-to-end script, is built by GitHub Actions on every commit, and is designed for deployment on AWS across two availability zones. The same structure fits any business that sells online, from a single brand to a multi-category marketplace.

# Project Description

## Background and motivation

Most online businesses start with a single application: one codebase and one database that handle accounts, products, orders and payments. That is the right choice at the start, but as the business grows the parts begin to pull against each other. A sale or festival campaign multiplies catalogue traffic while checkouts grow far less; a slow payment provider can tie up threads that the catalogue needs; and a change to the order flow requires redeploying everything. Teams then split the system into services that can be scaled, deployed and reasoned about separately.

Splitting a system brings its own problems, and those problems are the subject of this project. Once the order and the stock live in different databases, a database transaction can no longer keep them consistent. Once services send each other messages, a message can be lost, duplicated or delivered late. Once every service must check who is calling, authentication must work without a central bottleneck. The project builds a realistic e-commerce backend and solves each of these problems with an established pattern: the saga, the transactional outbox, idempotent consumers, and token-based authentication with public-key verification.

The starting point was the product-service exercise from the Scaler backend classes, in which a REST API proxied the public FakeStore API. Its original commit history is preserved in the repository. The exercise was turned into a full product service with its own database and then joined by six more services.

## Objectives

The project set out to:

1. Build a working e-commerce backend in which a customer can sign up, browse and search products, fill a cart, check out, pay, and receive email updates, and in which an administrator can manage the catalogue and user roles.
2. Keep data consistent across services without distributed transactions: never sell stock twice, never lose an order event, and never apply a payment twice.
3. Secure every endpoint with signed tokens and role checks, and verify every payment notification cryptographically.
4. Measure the read path under load, optimise it, and report the before and after numbers honestly.
5. Make the system easy to run, test and deploy: one command for local runs, automated tests and CI, container images, and a documented AWS deployment.

## Solution overview

Figure 1.1 shows the architecture. Clients call a single entry point, the **API gateway**, which checks the caller’s token, applies a rate limit and routes the request by path to one of the services. The services find each other through the **Eureka service registry**, so no address is hard-coded and several instances of a service can share the load. Each business service owns a separate MySQL schema. Redis serves three purposes: the gateway’s rate-limit counters, the product cache, and de-duplication of notifications. Kafka carries events between services.

@fig architecture | System architecture: gateway, registry, five business services, their databases, Redis and Kafka

The responsibilities are divided as follows:

- **api-gateway** (Spring Cloud Gateway): routing, token check at the edge, rate limiting per user or IP address, request ids for tracing, and CORS.
- **service-registry** (Eureka): registration and discovery of service instances.
- **user-service**: signup, login, refresh tokens, roles, and the public key set used by all other services to verify tokens.
- **product-service**: catalogue, categories, search and filtering, and stock reservation.
- **order-service**: cart, checkout saga, order lifecycle and expiry of unpaid orders.
- **payment-service**: payment links with Razorpay, Stripe or a mock provider, and signed webhooks.
- **notification-service**: emails for signup and order events, with retries and a dead-letter topic.

## Development process

The project was developed iteratively, one working increment at a time, as shown in Figure 1.2. Each increment added one service or one cross-cutting capability, was covered by tests, and was committed to Git only when the whole build passed. The repository history therefore reads as the build-up of the system: the imported class exercise, the multi-module build and local infrastructure, the move of product-service to MySQL, the user service, token security, the registry and gateway, the order service, stock release, the payment service, the notification service, the end-to-end test, containers and CI, the load-test baseline, the performance work, and the documentation.

@fig dev-process | Project development process: one increment per service or capability

Every increment followed the same loop. The requirement was written down first (for example, “a customer must never be charged for stock that does not exist”). The design was sketched, usually as a sequence of calls and the state each call changes. The code and its tests were written together, and the increment was finished only when the unit and integration tests passed and the end-to-end script still ran. Two real defects were found this way and are discussed later: a refresh-token reuse check that was silently rolled back, and two column types that did not match their entity mapping.

## Relevance

The patterns in this project are the ones used by large online retailers and by payment, travel and food-delivery platforms. Flipkart, Amazon and Swiggy all run checkout and payment as separate services connected by events; Razorpay and Stripe expect merchants to verify signed webhooks exactly as payment-service does; and the outbox pattern is a standard way to publish events reliably from a relational database. A small business could deploy this backend as it is, and the same design extends to marketplaces with many sellers, where the catalogue and the order pipeline must scale independently.

# Requirement Gathering

## Users

Four kinds of actor use the system, as shown in the use-case diagram in Figure 2.1:

- **Customer**: a shopper who signs up, browses and searches products, manages a cart, checks out, pays and follows orders.
- **Administrator**: a member of the store’s staff who manages products, categories and user roles, and can see any order.
- **Payment provider**: Razorpay or Stripe, which hosts the payment page and notifies the system of the result through a webhook.
- **Scheduler**: a timer inside order-service that cancels orders left unpaid after the payment window.

@fig use-cases | 0.92 | Use case diagram

## Use cases

@table Main use cases | 1.6,3.4,3.4
| Use case | Main flow | Alternative flows |
| Sign up | Customer submits name, email, phone and password. The account is created with the CUSTOMER role and a welcome email is sent. | Email already registered: 409 Conflict. Weak or invalid input: 400 with field errors. |
| Log in | Customer submits email and password and receives a 15-minute access token and a refresh token. | Wrong password or disabled account: 401 without saying which. |
| Refresh session | Client exchanges the refresh token for a new pair; the old refresh token is revoked. | Revoked token presented again: every session of that user is ended. |
| Browse and search | Anyone lists products page by page, or searches by text, category and price range. | Unknown product id: 404. |
| Manage cart | Customer adds, changes and removes items. The cart shows current prices. | Product does not exist: 404. |
| Check out | Customer submits a shipping address. Stock is reserved for every item, the order is created as PENDING_PAYMENT and a payment link is returned. | Not enough stock for any item: 409 and nothing is reserved. Payment service down: order cancelled and stock released. |
| Pay for order | Customer pays on the provider’s page. The provider’s webhook marks the payment SUCCEEDED and the order PAID; a confirmation email is sent. | Payment fails: order PAYMENT_FAILED, stock released, email sent. |
| Cancel order | Customer cancels an unpaid order; its stock goes back on sale. | Order already paid: 409. |
| Expire unpaid orders | Every minute the scheduler cancels orders still unpaid after 30 minutes. | None. |
| Manage catalogue | Administrator creates, updates and deletes products and creates categories. | Not an administrator: 403. |
| Manage roles | Administrator grants or removes the ADMIN role. | None. |

## Functional requirements

@table Functional requirements | 0.7,6.3,1.4
| Id | Requirement | Service |
| FR-1 | Customers can sign up with a unique email; passwords are stored only as BCrypt hashes. | user |
| FR-2 | Login returns a signed access token and a refresh token; refresh rotates the token; logout revokes it. | user |
| FR-3 | Administrators can change user roles; customers can read their own profile. | user |
| FR-4 | Anyone can list, view and search products by text, category and price range, with paging and sorting. | product |
| FR-5 | Administrators can create, update and delete products and categories. | product |
| FR-6 | Stock is reserved for all items of an order or for none, and released when an order is cancelled. | product |
| FR-7 | Each customer has one cart; items can be added, changed and removed; the cart shows current prices. | order |
| FR-8 | Checkout creates an order with price snapshots and returns a payment link. | order |
| FR-9 | Orders move through PENDING_PAYMENT, PAID, PAYMENT_FAILED and CANCELLED; unpaid orders expire. | order |
| FR-10 | Payments can be taken through Razorpay, Stripe or a mock provider, chosen by configuration. | payment |
| FR-11 | Payment results arrive by signed webhook; a webhook is applied at most once. | payment |
| FR-12 | Customers receive emails on signup, order placed, order confirmed and order cancelled. | notification |
| FR-13 | All external traffic enters through one gateway that routes by path. | gateway |

## Non-functional requirements

@table Non-functional requirements | 1.6,4.6,2.6
| Quality | Requirement | How it is met |
| Consistency | No overselling; no lost or duplicated order and payment events. | Atomic conditional update, saga with compensation, outbox, idempotent consumers. |
| Security | Every non-public endpoint needs a valid token; admin actions need the ADMIN role; webhooks must be authentic. | RS256 JWT checked at gateway and services, role checks, HMAC-SHA256 webhooks. |
| Performance | Product page under 50 ms at p95 under 20 concurrent clients; search must not scan the whole table. | Redis cache, FULLTEXT and composite indexes (measured in Chapter 5). |
| Availability | Failure of email or payment provider must not stop browsing or checkout of other customers. | Asynchronous events, retries, dead-letter topic, timeouts on service calls. |
| Scalability | Services scale independently; any instance can serve any request. | Stateless services, Eureka discovery, client-side load balancing. |
| Abuse protection | A single client cannot flood the system. | Gateway rate limit: 20 requests per second, bursts of 40, per user or IP. |
| Maintainability | Each service can be changed and deployed alone. | Database per service, versioned schema migrations (Flyway), multi-module build. |
| Observability | A request can be traced across services. | X-Request-Id header added at the gateway; Actuator health endpoints. |
| Portability | Runs the same on a laptop, in CI and in the cloud. | Docker images, Compose, configuration through environment variables. |

## Feature set

@table Feature set by service | 1.9,6.5
| Service | Features |
| api-gateway | Path routing with load balancing (`lb://`), JWT check, Redis token-bucket rate limiting, request ids, CORS, public-path allow list. |
| user-service | Signup, login, refresh-token rotation with reuse detection, logout, roles, admin bootstrap, JWKS endpoint, USER_REGISTERED event. |
| product-service | Product and category CRUD, paged listing, text search, category and price filters, stock reserve and release, Redis cache, FakeStore mode. |
| order-service | Cart, checkout saga, order history, cancellation, payment-window expiry, outbox relay, payment-event listener. |
| payment-service | Payment links (Razorpay Payment Links, Stripe Checkout Sessions, mock page), signed webhooks, idempotent creation per order, outbox. |
| notification-service | HTML emails for four events, de-duplication in Redis, retries with back-off, dead-letter topics. |
| service-registry | Eureka server and dashboard. |

# Class Diagrams

This chapter describes the low-level design. Every service follows the same layered structure: **controllers** receive HTTP requests and validate input; **services** hold the business rules and transaction boundaries; **repositories** (Spring Data JPA) read and write the database; **models** are JPA entities; and **DTOs** (Java records) are the request and response shapes, so entities never leave a service. Cross-cutting concerns live in **config** (security, cache, clients) and **exceptions** (one handler per service that returns RFC 7807 problem details).

## product-service

The product model (Figure 3.1) keeps the structure from the class exercise. `BaseModel` is a mapped superclass that gives every entity an id and creation and update timestamps. `Product` belongs to one `Category` (many-to-one) and carries a stock quantity and a version used for optimistic locking.

`ProductService` is an interface with two implementations, selected by configuration. `SelfProductService` reads and writes MySQL and is the default; `FakeStoreProductService` proxies the public FakeStore API, as in the original exercise. The controller depends only on the interface, so the choice is a configuration change. This is the **Strategy** pattern combined with dependency inversion. `InventoryService` is separate because stock changes have different rules from catalogue edits: they must be atomic, and they must evict the cache only after commit. `OrderEventHandler` consumes ORDER_CANCELLED events and releases stock exactly once by recording each event id it has applied.

@figL class-product-service | Class diagram of product-service

## user-service

user-service (Figure 3.2) has three entities. A `User` has many `Role`s (many-to-many through a join table) and many `RefreshToken`s. A refresh token stores only the SHA-256 hash of the token value, so a database leak does not reveal usable tokens.

`AuthService` implements signup, login, refresh and logout. `TokenService` creates access tokens with the encoder configured in `JwtConfig`, which loads an RSA key pair and computes the key id as the key’s thumbprint. `JwksController` publishes the public half of the key so that other services can verify tokens without calling user-service. `UserEventPublisher` sends USER_REGISTERED to Kafka only after the signup transaction commits, so an event is never sent for a user that was rolled back.

@figL class-user-service | Class diagram of user-service

## order-service

order-service (Figure 3.3) contains the cart and the order. A `Cart` belongs to one user and is composed of `CartItem`s; an `Order` is composed of `OrderItem`s and embeds a `ShippingAddress`. Order items store a snapshot of the title and unit price at checkout time, so later price changes do not alter past orders.

`OrderService` runs the checkout saga and the state changes. It talks to other services through `ProductClient` and `PaymentClient`, both built on a load-balanced REST client with connection and read timeouts, so a slow service fails fast instead of holding threads. `OutboxService` writes events into the `outbox_events` table; its transaction propagation is MANDATORY, which makes it impossible to write an event outside the transaction that changes the order. `OutboxPublisher` relays those rows to Kafka. `PaymentEventListener` receives payment results and calls `markPaid` or `markPaymentFailed`, both of which are safe to repeat.

@figL class-order-service | Class diagram of order-service

## payment-service

payment-service (Figure 3.4) is built around the **Strategy** pattern. `PaymentGateway` declares three operations: its name, creating a payment link, and parsing and verifying a webhook. `RazorpayPaymentGateway`, `StripePaymentGateway` and `MockPaymentGateway` implement it, and `PaymentGatewayRegistry` collects all implementations that Spring finds and returns the configured one. Adding a new provider means adding one class; `PaymentService` does not change. `PaymentService` creates at most one payment per order (a unique key on the order id), and applies webhook outcomes only to payments that are still CREATED, which makes repeated webhooks harmless.

@figL class-payment-service | Class diagram of payment-service (Strategy pattern)

## Design patterns used

@table Design patterns and where they are used | 2,3,3.4
| Pattern | Where | Why |
| Strategy | `ProductService`, `PaymentGateway` | Switch data source or payment provider by configuration. |
| Repository | All `*Repository` interfaces | Keep persistence out of business logic. |
| DTO | `dtos` packages (Java records) | Stable API shapes; entities never serialised. |
| Saga (orchestrated) | `OrderService.checkout` | Consistency across services without distributed transactions. |
| Transactional outbox | `OutboxService`, `OutboxPublisher` | Change and event committed atomically. |
| Idempotent consumer | `OrderEventHandler`, `DeduplicationService`, `markPaid` | Kafka delivers at least once. |
| Cache-aside | `@Cacheable` on product reads | Serve hot reads from memory. |
| API gateway | api-gateway | One entry point for routing and cross-cutting checks. |
| Service registry | Eureka | Find instances without fixed addresses. |
| Template method | `TransactionTemplate` in checkout | Explicit, short transactions between remote calls. |

# Database Schema Design

## Approach

Each service owns one MySQL schema and connects with its own database user that has rights only on that schema. No service reads another service’s tables. Where one service refers to another service’s data, for example an order item’s `product_id` or an order’s `user_id`, the reference is a plain column with an index and **no foreign key**, because the two rows live in different databases; consistency across services is the job of the saga and the events. Inside a schema, foreign keys are enforced normally. Schemas are created and changed only through versioned Flyway migrations, and Hibernate validates at start-up that the entities match the tables, which is how two column-type mismatches were caught during development.

Figure 4.1 shows all four schemas.

@figL er-diagram | Database schemas, one per service

## Tables

The schema is described below in the same textual form as the template.

### user_db

- **users**: id, email, password_hash, name, phone, enabled, created_at, updated_at. Primary Key(id). Unique(email).
- **roles**: id, name (CUSTOMER or ADMIN). Primary Key(id). Unique(name).
- **user_roles**: user_id, role_id. Primary Key(user_id, role_id).
- **refresh_tokens**: id, user_id, token_hash (SHA-256 hex, 64 characters), expires_at, revoked_at, created_at. Primary Key(id). Unique(token_hash).

### product_db

- **categories**: id, name, description, created_at, updated_at. Primary Key(id). Unique(name).
- **products**: id, title, description, price, image_url, category_id, stock_quantity, version, created_at, updated_at. Primary Key(id). FULLTEXT(title, description). Index(category_id, price).
- **processed_events**: event_id, processed_at. Primary Key(event_id).

### order_db

- **carts**: id, user_id, created_at, updated_at. Primary Key(id). Unique(user_id).
- **cart_items**: id, cart_id, product_id, quantity. Primary Key(id). Unique(cart_id, product_id).
- **orders**: id, user_id, user_email, status, total_amount, currency, ship_name, ship_line1, ship_line2, ship_city, ship_state, ship_postal_code, ship_phone, payment_id, payment_link, version, created_at, updated_at. Primary Key(id). Index(user_id, created_at). Index(status, created_at).
- **order_items**: id, order_id, product_id, product_title, unit_price, quantity. Primary Key(id).
- **outbox_events**: id (UUID), topic, message_key, payload (JSON), attempts, created_at, published_at. Primary Key(id). Index(published_at, created_at).

### payment_db

- **payments**: id, order_id, user_id, amount, currency, status, gateway, gateway_reference, payment_link, failure_reason, created_at, updated_at. Primary Key(id). Unique(order_id). Unique(gateway_reference).
- **outbox_events**: same structure as in order_db.

## Foreign keys

- user_roles(user_id) refers users(id)
- user_roles(role_id) refers roles(id)
- refresh_tokens(user_id) refers users(id)
- products(category_id) refers categories(id)
- cart_items(cart_id) refers carts(id)
- order_items(order_id) refers orders(id)

Cross-service references (not enforced by the database): orders.user_id and carts.user_id refer to users.id in user_db; cart_items.product_id and order_items.product_id refer to products.id in product_db; payments.order_id refers to orders.id in order_db.

## Cardinality of relations

- Between users and roles: m:m (through user_roles)
- Between refresh_tokens and users: m:1
- Between products and categories: m:1
- Between carts and users: 1:1
- Between cart_items and carts: m:1
- Between order_items and orders: m:1
- Between orders and users: m:1
- Between payments and orders: 1:1 (unique order_id)

## Key design decisions

- **Money as DECIMAL(12,2)** and `BigDecimal` in Java. Floating-point types cannot represent amounts such as 0.10 exactly.
- **Price snapshot in order_items.** The order keeps the title and price paid, independent of later catalogue changes.
- **Version columns** on products and orders for optimistic locking, so two concurrent updates cannot silently overwrite each other.
- **Status indexes** on orders, because the expiry job looks up the oldest PENDING_PAYMENT orders every minute.
- **Unique order_id in payments**, so a retried checkout call can never create a second payment for the same order.
- **Outbox ids are UUIDs** generated by the service, and are reused as Kafka event ids for de-duplication downstream.

## Order lifecycle

The `status` column of `orders` follows the state machine in Figure 4.2. Every transition is guarded in code: for example, a PAYMENT_SUCCEEDED event for an order that is no longer PENDING_PAYMENT is not applied but logged for a refund.

@fig order-states | 0.85 | Order states and transitions

# Feature Development Process

## Feature chosen

The template asks for one key feature in depth. This chapter takes **checkout with payment** for the request flow, because it involves every service and shows how consistency is kept, and then the **product read path** (product page and search) for the performance work, because it receives by far the most traffic in any store and is where the optimisation was measured.

## Checkout: request flow

### API request

The client calls the gateway with the access token from login:

```
POST /api/orders/checkout
Authorization: Bearer eyJraWQiOiJ...  (RS256 access token)
Content-Type: application/json

{
  "shippingAddress": {
    "name": "Test Customer", "line1": "12 MG Road", "line2": "Apt 4",
    "city": "Bengaluru", "state": "KA", "postalCode": "560001",
    "phone": "9999999999"
  }
}
```

The response is 201 Created with the order and the payment link:

```
{
  "id": 3, "status": "PENDING_PAYMENT", "totalAmount": 1198.00, "currency": "INR",
  "items": [ { "productId": 16, "productTitle": "...", "unitPrice": 599.00, "quantity": 2 } ],
  "paymentId": "...", "paymentLink": "http://localhost:8080/api/payments/mock/checkout/..."
}
```

### Services that handle the request

Figure 5.1 shows the full sequence. In order:

1. **api-gateway** checks the token signature against user-service’s public key, applies the rate limit, adds an `X-Request-Id`, and forwards the request to an instance of order-service found through Eureka.
2. **order-service** verifies the token again (no service trusts the network), reads the cart, and asks **product-service** for the current price of each item.
3. order-service asks product-service to **reserve stock** for all items in one call. product-service runs one conditional update per item inside one transaction; if any item is short, the whole reservation rolls back and checkout stops with 409 Conflict.
4. order-service saves the order as PENDING_PAYMENT, writes an ORDER_PLACED event to its outbox table and empties the cart, **all in one local transaction**.
5. order-service asks **payment-service** for a payment link. payment-service creates the payment row and calls the configured provider.
6. The customer pays on the provider’s page. The provider calls the webhook; payment-service verifies the signature, marks the payment SUCCEEDED and writes PAYMENT_SUCCEEDED to its outbox.
7. order-service consumes the event, marks the order PAID and emits ORDER_CONFIRMED; **notification-service** sends the confirmation email.

@figL seq-checkout | Checkout saga: reserve stock, create order, take payment

### Model, view and controller

The backend is an API, so the “view” is the JSON representation. The flow through the MVC layers of order-service is:

- **Controller** (`OrderController.checkout`): binds and validates the JSON body into `CheckoutRequestDto` with Bean Validation, reads the user id, email and name from the verified token, and calls the service. It contains no business logic.
- **Service** (`OrderService.checkout`): the saga. It uses short programmatic transactions (`TransactionTemplate`) so that no database transaction stays open while another service is being called.
- **Model and repositories**: `Order`, `OrderItem`, `Cart` and `OutboxEvent` entities, saved through Spring Data repositories.
- **View**: `OrderDto.from(order)` builds the response record, which Jackson writes as JSON.

The core of the saga is shown below (simplified from `OrderService`):

```
// 1. Price the cart and reserve stock. Nothing is written locally until stock is secured.
for (Line line : lines) {
    ProductDto product = productClient.getProduct(line.productId());
    order.addItem(OrderItem.of(product, line.quantity()));
}
productClient.reserveStock(stock, customer.bearerToken());

// 2. Save the order and its event atomically; empty the cart.
Order saved;
try {
    saved = transactionTemplate.execute(tx -> {
        Order o = orderRepository.save(order);
        outboxService.enqueue(OrderEvent.TOPIC, String.valueOf(o.getId()),
                OrderEvent.of(ORDER_PLACED, o, null, clock.instant()));
        cartRepository.findByUserId(customer.userId()).ifPresent(c -> c.getItems().clear());
        return o;
    });
} catch (RuntimeException e) {
    productClient.releaseStock(stock, customer.bearerToken());   // compensation
    throw e;
}

// 3. Payment link. On failure, cancel the order: ORDER_CANCELLED releases the stock.
try {
    payment = paymentClient.createPayment(new CreatePaymentRequest(saved.getId(), ...));
} catch (ServiceUnavailableException e) {
    transactionTemplate.executeWithoutResult(tx -> cancel(saved.getId(), "Payment could not be started"));
    throw e;
}
```

### Preventing overselling

The simplest way to take stock, reading the quantity, checking it and writing it back, is unsafe: two checkouts can read the same quantity at the same moment and both succeed. product-service instead does the check and the change in a single SQL statement, which the database executes atomically under a row lock:

```
update Product p
   set p.stockQuantity = p.stockQuantity - :quantity,
       p.version = p.version + 1
 where p.id = :id and p.stockQuantity >= :quantity
```

The statement returns the number of rows changed: 1 means the stock was taken, 0 means there was not enough. Items are processed in product-id order, so two orders that share products always lock rows in the same order and cannot deadlock. An integration test checks that a reservation with one short item leaves every other item’s stock unchanged.

### Reliable events: the transactional outbox

If order-service saved the order and then sent the event to Kafka directly, a crash between the two steps would leave an order that no other service knows about; sending first and saving second has the opposite problem. The outbox solves this by writing the event into a table in the **same transaction** as the order. A scheduled relay (`OutboxPublisher`) reads unpublished rows every second, in creation order, sends each to Kafka, waits for the acknowledgement and only then marks the row published. Rows are read with `SELECT ... FOR UPDATE SKIP LOCKED`, so several instances of the service can run the relay without sending the same row twice at the same time. If Kafka is down the relay stops at the first failure and retries later, keeping events in order.

Delivery is therefore **at least once**: after a crash at the wrong moment an event can be sent twice. Every consumer is idempotent. product-service records applied event ids in `processed_events` in the same transaction as the stock release; notification-service claims each event id in Redis with `SET NX` and a seven-day expiry before sending an email; and the order and payment state machines ignore transitions that have already happened. Figure 5.2 shows the topics and consumers.

@fig kafka-events | Event flow over Kafka

### Payment webhooks

A webhook is an HTTP call from the payment provider to a public URL. Anyone can call that URL, so payment-service accepts a webhook only if its signature is valid. Razorpay signs the raw request body with HMAC-SHA256 and a shared secret; Stripe signs a timestamp and the body. payment-service recomputes the signature over the exact bytes received and compares the two values with `MessageDigest.isEqual`, which takes the same time whether the first or the last byte differs, so the comparison leaks nothing about the expected value. For Stripe it also rejects timestamps older than five minutes, which stops an attacker from replaying a captured webhook. Six unit tests cover valid, tampered, wrongly-signed and replayed webhooks.

### Failure handling

@table How checkout handles failures | 2.6,5.6
| Failure | Behaviour |
| Not enough stock | Reservation rolls back entirely; 409 to the customer; nothing saved. |
| product-service down | Call times out after 5 s; 503 to the customer; nothing saved. |
| Saving the order fails | Stock released immediately; error returned. |
| payment-service down | Order cancelled; ORDER_CANCELLED releases stock; 503 returned. |
| Customer never pays | Expiry job cancels the order after 30 minutes; stock released. |
| Payment fails | PAYMENT_FAILED event; order PAYMENT_FAILED; stock released; email sent. |
| Webhook delivered twice | Second delivery finds payment already final; no change. |
| Kafka down | Events wait in the outbox and are sent when Kafka returns. |
| Email server down | Retries with exponential back-off, then the dead-letter topic. |

## Product read path: request flow

A product page is `GET /api/products/{id}`; search is `GET /api/products/search?q=speaker&category=electronics&minPrice=1000&maxPrice=1500&page=0&size=20`. Both are public, so the gateway applies only the rate limit and forwards them to product-service. `ProductController` binds the query parameters into a `ProductSearchCriteria` record and calls `ProductService`. For search, `ProductSpecifications` builds a JPA Criteria query from whichever criteria are present, the repository runs it with paging, and the page of entities is mapped to `ProductResponseDto` records.

## Performance optimisation

### Baseline and bottlenecks

The baseline was measured first, using the harness committed with the code (`benchmarks/run.sh`), on 100,017 products. Three problems appeared:

1. **Every product page went to MySQL**, although a product changes rarely and is read constantly.
2. **Text search used `LIKE '%speaker%'`**. A pattern that starts with a wildcard cannot use a B-tree index, so every search read the whole table: EXPLAIN ANALYZE showed a table scan of 100,017 rows taking 161 ms for the count query alone.
3. **Category and price filtering scanned the table** as well, and each page of results ran one extra query per product to load its category (the N+1 problem).

### Optimisation 1: Redis cache for product reads

Product reads use the **cache-aside** pattern through Spring’s cache abstraction (Figure 5.3). On a read, the cache is checked first; on a miss, the product is loaded from MySQL and stored in Redis as JSON with a ten-minute time-to-live. Updates and deletes evict the entry.

```
@Cacheable(cacheNames = CacheConfig.PRODUCTS, key = "#id")
@Transactional(readOnly = true)
public ProductResponseDto getProductById(Long id) {
    return productRepository.findWithCategoryById(id)
            .map(ProductResponseDto::from)
            .orElseThrow(() -> new ProductNotFoundException(id));
}
```

The cached value includes the stock level, so stock changes must evict it too, and the timing matters. If the entry is evicted before the transaction commits, a read that arrives in between misses the cache, reads the old stock from the database, and puts the old value back in the cache for ten minutes. `InventoryService` therefore registers the eviction to run **after commit**:

```
TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
    @Override
    public void afterCommit() {
        request.items().forEach(i -> cache.evict(i.productId()));
    }
});
```

@fig seq-product-cache | 0.9 | Cache-aside read and eviction after commit

### Optimisation 2: FULLTEXT search

A migration adds a FULLTEXT index on `(title, description)`. MySQL keeps such an index as an inverted index: for each word, the list of rows that contain it. JPA has no syntax for `MATCH ... AGAINST`, so a small Hibernate `FunctionContributor` registers a `match_against` function that renders to `match(title, description) against (? in boolean mode)`. The search text is turned into a boolean-mode query in which every word is required and matched as a prefix, so “wireless speak” becomes `+wireless* +speak*`. Characters that have a meaning in boolean mode are removed from user input, so a user cannot change the structure of the query. Words shorter than three characters are not in the index, so a query made only of such words falls back to a prefix match on the title.

### Optimisation 3: composite index and fetch join

A composite index on `(category_id, price)` lets MySQL find a category’s products already sorted by price and read only the requested price range. The repository methods used for listing and search are annotated with `@EntityGraph(attributePaths = "category")`, so each page loads its categories in the same SQL query through a join instead of one query per product.

### Benchmark method

- **Data**: 100,017 products in 5 categories, generated deterministically by `benchmarks/seed-products.sql`.
- **Load**: ApacheBench, 10,000 requests per scenario, 20 concurrent keep-alive connections, after 500 warm-up requests.
- **Target**: product-service directly on port 8082, so the gateway does not affect the result.
- **Rounds**: three rounds, alternating the baseline build (indexes dropped, no cache) and the optimised build, to spread any background load fairly. The median of the three rounds is reported.
- **Machine**: Apple M4 (10 cores), 16 GB memory, MySQL 8.4 and Redis 7.4 in Docker on the same machine.

### Results

@table Benchmark results, median of three rounds | 2.9,1.4,1.4,1.3,1.1,1.1
| Scenario | Baseline req/s | Optimised req/s | Change | Baseline p95 | Optimised p95 |
| Product by id | 1,131 | 2,965 | 2.6× | 42 ms | 15 ms |
| Text search “speaker” | 70.7 | 145.5 | 2.1× | 471 ms | 228 ms |
| Category and price filter | 457 | 443 | none | 85 ms | 98 ms |

@fig benchmark | Throughput and 95th-percentile latency before and after optimisation

@table Database cost of single queries (EXPLAIN ANALYZE) | 2.8,2.8,2.8
| Query | Before | After |
| Count of products matching “speaker” | Table scan, 100,017 rows, 161 ms | Full-text index search, 8,339 rows, 10 ms |
| Count of electronics priced 1,000 to 1,500 | Table scan, 100,017 rows, 31 ms | Covering index lookup, 20,005 rows, 2.9 ms |

### Discussion

- **Product page.** A cache hit costs one Redis lookup and no database work, so throughput rose 2.6 times and p95 latency fell from 42 ms to 15 ms. The test reads one popular product, which is the best case; real traffic spreads over many products, so the hit rate and the gain would be lower, though still large for the popular products that make up most traffic.
- **Text search.** The query itself became 16 times faster, and end-to-end throughput doubled. The remaining time is spent building and serialising the page of results in Java, which is now the larger cost.
- **Category and price filter.** The index made the database query ten times cheaper, but the HTTP request did not get faster: even the baseline query was cheap (31 ms for the count and 2 ms for the page), so the request time is dominated by the application. This is an honest negative result and a useful lesson: an index only helps a request if the database was the bottleneck. The index still matters as the catalogue grows, because a table scan grows with every product added while an index lookup barely does. The next step for this endpoint would be to profile the application, not to add more indexes.
- **Variation.** The laptop was running other work, and the baseline product-page throughput varied between 659 and 1,760 requests per second across rounds. Taking the median of alternating rounds reduces the effect, and every round showed the same direction of change. All raw results are committed in `benchmarks/results/`.

## Testing

@table Automated tests | 2.2,0.8,5.4
| Service | Tests | What they check |
| user-service | 4 | Signup and login, refresh rotation, reuse detection ends all sessions, logout. |
| product-service | 20 | Service logic, stock all-or-nothing, controller security (401, 403, 400), event idempotency, FULLTEXT query building. |
| order-service | 9 | Checkout success, out of stock, payment failure compensation, idempotent payment events, expiry. |
| payment-service | 10 | Webhook signatures (valid, tampered, replayed), idempotent creation, outcome applied once. |
| notification-service | 4 | Templates, de-duplication, event handling. |
| api-gateway | 3 | Public and protected routes, request id. |
| End to end | script | Signup, two checkouts through the gateway, one paid and one failed, stock and five emails checked. |

The tests found two real defects during development. First, the refresh-token reuse check revoked the user’s sessions and then threw an exception, and the exception rolled back the revocation; the transaction was changed with `noRollbackFor`, and a test now covers it. Second, two columns were declared as CHAR in the migrations but mapped as VARCHAR in the entities; Hibernate’s schema validation stopped the service at start-up, and the migrations were corrected before release.

# Deployment Flow

## Build and delivery pipeline

Every push to GitHub runs the pipeline in Figure 6.1. GitHub Actions builds all modules with Java 21, runs the 50 tests, and builds a container image for each of the seven services from one multi-stage `Dockerfile`. The image is layered so that dependencies, which change rarely, sit in lower layers that are reused, and only the small application layer changes between releases. Images run as a non-root user on a minimal Java runtime image. For production, the images would be pushed to Amazon ECR and rolled out to the environment described below.

@fig ci-cd | Build, test and delivery pipeline

## Target architecture on AWS

Figure 6.2 shows the proposed AWS deployment in the ap-south-1 (Mumbai) region, chosen to be close to Indian customers and payment providers. Everything runs in one VPC spread across two availability zones, so the loss of one data centre does not stop the store.

@figL aws-deployment | Proposed AWS deployment across two availability zones

### VPC and subnets

The VPC (10.0.0.0/16) has three tiers of subnets in each availability zone:

- **Public subnets** hold only the Application Load Balancer nodes and NAT gateways. They are the only resources with routes to and from the internet.
- **Private application subnets** hold the service instances. They have no public addresses; they reach the internet (for example Razorpay and Stripe APIs) only outbound, through the NAT gateway.
- **Private data subnets** hold the databases, cache and Kafka brokers, with no internet route at all.

### EC2 and Elastic Beanstalk

The services run on EC2 instances managed by **Elastic Beanstalk** (with its Docker platform) or, equivalently, by Amazon ECS. Elastic Beanstalk is managed infrastructure: given a container image and configuration, it creates the Auto Scaling group, the load balancer target group, health checks and rolling deployments, so the team does not manage servers by hand. Each environment keeps at least one instance per availability zone and scales out on CPU or request count. A new version is deployed by rolling update: instances are replaced in batches, and a batch that fails its health check stops the rollout. Eureka runs as two peer-replicated instances, one per zone; on ECS, AWS Cloud Map could replace it.

### Security groups

Security groups act as stateful firewalls around each tier, and each allows traffic only from the tier in front of it:

@table Security groups | 1.4,3.2,3.8
| Group | Inbound allowed | Purpose |
| sg-alb | 443 from 0.0.0.0/0 | Internet traffic over HTTPS only (certificate from ACM). |
| sg-app | 8080 to 8085 from sg-alb and from sg-app | Load balancer to gateway; service-to-service calls. |
| sg-data | 3306, 6379, 9092 from sg-app only | MySQL, Redis and Kafka reachable only by the services. |

Internal endpoints such as stock reservation and payment creation are never routed by the gateway, and the security groups add a second layer: they are unreachable from outside the VPC.

### RDS

MySQL runs on **Amazon RDS** in Multi-AZ mode: a primary in one zone and a synchronously replicated standby in the other, with automatic failover in about a minute. RDS handles backups, point-in-time recovery, patching and storage growth. The four schemas can share one instance at first, each with its own user, and be moved to separate instances when one service’s load requires it, without any code change. Read replicas could be added for the catalogue if reads outgrow the cache.

### Cache

Redis runs on **Amazon ElastiCache** with a replica in the second zone and automatic failover. It holds the product cache, the gateway’s rate-limit counters and the notification de-duplication keys; all three can be rebuilt if the cache is lost, so it needs no backup.

### Kafka and other services

Kafka runs on **Amazon MSK** with a broker in each zone and topics replicated across them. Secrets such as database passwords, the JWT signing key and payment keys are kept in **AWS Secrets Manager** and injected as environment variables, so they never appear in the code or the image. **CloudWatch** collects logs and metrics and raises alarms; **SES** sends the emails; **Route 53** provides DNS; and **ACM** provides the TLS certificate for the load balancer.

### Request path in production

A customer’s request resolves through Route 53 to the load balancer, which terminates TLS and forwards to a healthy api-gateway instance in either zone. The gateway checks the token and the rate limit (in ElastiCache) and forwards to a service instance found through Eureka. The service reads and writes RDS, publishes events to MSK, and responds back along the same path.

### Estimated cost

A minimal production set-up (two small instances per zone, a db.t4g.medium Multi-AZ database, a small ElastiCache pair, a three-broker MSK cluster and the load balancer) is estimated at roughly 600 to 800 US dollars a month in ap-south-1, of which MSK and the NAT gateways are the largest items. For a small store, replacing MSK with a self-managed single Kafka node, or with Amazon SQS and SNS, would cut the cost by about half.

# Technologies Used

## Java 21 and Spring Boot 3

**What it is.** Java is a statically typed language running on the JVM; version 21 is a long-term-support release that adds records, pattern matching and virtual threads. Spring Boot builds on the Spring Framework to give production-ready applications with embedded web servers, auto-configuration and health and metrics endpoints.

**How it is used here.** All seven services are Spring Boot 3.3 applications in one multi-module Maven build. Records are used for every DTO. Spring Web provides the REST controllers, Spring Validation checks input, Spring Data JPA the repositories, Spring Security the token checks, and Spring Boot Actuator the health endpoints used by Docker and the load balancer.

**Real-world use.** Spring Boot is the most widely used Java framework for backend services; Netflix, Amazon and many Indian companies such as Paytm and Flipkart run large estates of Spring-based services.

## Spring Cloud: Gateway, Eureka and LoadBalancer

**What it is.** Spring Cloud provides the building blocks of distributed systems. Spring Cloud Gateway is a reactive API gateway built on Project Reactor and Netty; Eureka, originally from Netflix, is a service registry; Spring Cloud LoadBalancer picks an instance on the client side.

**How it is used here.** The gateway routes `/api/**` by path to `lb://service-name` addresses, checks tokens, limits request rates with Redis and adds request ids. Each service registers with Eureka at start-up and sends heartbeats; clients resolve names to instances and spread calls between them.

**Real-world use.** Netflix built Eureka and its Zuul gateway to run hundreds of services; API gateways such as Kong, AWS API Gateway and Spring Cloud Gateway sit in front of most microservice systems.

## MySQL, JPA, Hibernate and Flyway

**What it is.** MySQL is an open-source relational database; its InnoDB engine provides transactions, row-level locking, B-tree and FULLTEXT indexes. JPA is the standard Java persistence API, and Hibernate is its most widely used implementation. Flyway applies versioned SQL migrations.

**How it is used here.** Each service has its own schema; migrations create and change tables; Hibernate validates the mapping at start-up. JPQL bulk updates implement the atomic stock change; a custom Hibernate function exposes FULLTEXT search to Criteria queries; entity graphs avoid N+1 queries; version columns provide optimistic locking.

**Real-world use.** MySQL runs at very large scale at companies such as Meta, Uber, Booking.com and Shopify; versioned migrations are standard practice wherever databases change alongside code.

## Apache Kafka

**What it is.** Kafka is a distributed, replicated log. Producers append messages to topics split into partitions; consumers in a group share the partitions and track their position, so messages can be replayed and many independent consumers can read the same stream.

**How it is used here.** Three topics carry user, order and payment events. Messages are keyed by order or user id, so all events for one order go to the same partition and are consumed in order. The cluster runs in KRaft mode without ZooKeeper. notification-service retries failed messages with exponential back-off and then moves them to a dead-letter topic for inspection.

**Real-world use.** LinkedIn created Kafka for activity streams; Uber, Netflix, Swiggy and Zomato use it for order events, tracking and analytics; banks use it to stream transactions to fraud detection.

## Redis

**What it is.** Redis is an in-memory data store with data structures such as strings, hashes and sorted sets, atomic operations and key expiry, typically answering in well under a millisecond.

**How it is used here.** Product cache (cache-aside with JSON values and a time-to-live), token-bucket rate limiting at the gateway (implemented in Redis scripts so each check is atomic), and de-duplication of notifications with `SET NX` and an expiry.

**Real-world use.** Twitter, GitHub, Stack Overflow and Snapchat use Redis for caching, sessions, rate limits, leaderboards and queues.

## Security: OAuth2 resource server, JWT and BCrypt

**What it is.** A JSON Web Token is a signed set of claims. With RS256, the issuer signs with a private RSA key and anyone can verify with the public key, which is published as a JSON Web Key Set (JWKS). BCrypt is a deliberately slow password hash with a built-in salt.

**How it is used here.** user-service signs 15-minute access tokens that contain the user id, email and roles; the gateway and every service verify them locally with the published key, so there is no call to user-service per request and no shared secret to leak. Refresh tokens are random, stored only as hashes, rotated on every use, and reuse of an old token ends all of the user’s sessions. Passwords use BCrypt with cost 12.

**Real-world use.** Google, Microsoft, Auth0 and Okta issue RS256 JWTs and publish JWKS endpoints; refresh-token rotation with reuse detection is recommended by the OAuth 2.0 security best-practice guidance.

## Payment providers: Razorpay and Stripe

**What it is.** Payment providers host the card and UPI payment pages so that a merchant never handles card data. Razorpay Payment Links and Stripe Checkout Sessions create a hosted payment page for an amount and notify the merchant by signed webhook.

**How it is used here.** Both providers are called through their REST APIs with Spring’s `RestClient`, without vendor SDKs, behind one `PaymentGateway` interface. A mock gateway with its own hosted page allows the full flow to be tested locally and in CI without accounts.

**Real-world use.** Razorpay is widely used by Indian businesses; Stripe by businesses worldwide. Both require webhook signature verification as shown in this project.

## Docker, Docker Compose and GitHub Actions

**What it is.** Docker packages an application with its runtime into an image that runs the same everywhere; Compose starts a set of containers with their networks and dependencies; GitHub Actions runs build pipelines on every push.

**How it is used here.** One multi-stage Dockerfile builds any service; Compose starts MySQL, Redis, Kafka and Mailpit, and with the `app` profile all seven services, with health checks and start-up ordering. GitHub Actions builds, tests and builds images on every push.

**Real-world use.** Containers are the standard unit of deployment on AWS ECS, Elastic Beanstalk, Kubernetes and most cloud platforms; continuous integration on every commit is standard practice in software teams.

## Supporting tools

@table Supporting tools | 2.2,6.2
| Tool | Use |
| JUnit 5, Mockito, MockMvc | Unit, controller and security tests. |
| H2 (MySQL mode) | In-memory database for integration tests. |
| springdoc-openapi | Swagger UI for every service. |
| Mailpit | Local SMTP server and web inbox for checking emails. |
| ApacheBench | Load generation for the benchmarks. |
| Lombok | Removes boilerplate getters and setters from entities. |
| Python (standard library) | Generates all diagrams in this report as SVG. |
| LibreOffice | Converts this report to PDF and Word. |

# Conclusion

## Key takeaways

- **Consistency without distributed transactions is a design task, not a library.** The saga, the outbox and idempotent consumers each solve a specific failure: a step that fails halfway, a crash between saving and sending, and a message that arrives twice. Writing down each failure case first (Table 5.1) and then choosing the pattern was more effective than adopting patterns up front.
- **Concurrency bugs are prevented in the database.** A single conditional `UPDATE` is simpler and safer than locks in application code. The same applies to unique keys for idempotent payment creation.
- **Transaction boundaries matter in detail.** Two real issues came from them: an exception that rolled back a security measure, and a cache eviction that would have stored stale data if it ran before commit.
- **Measure before and after, and report what is found.** The cache and the FULLTEXT index made large improvements; the composite index did not change end-to-end speed. Knowing which part of a request costs the time prevents optimising the wrong thing.
- **Security is layered.** Tokens are checked at the gateway and again in each service, internal endpoints are not routed, webhooks are signed, and in production the security groups block internal traffic from outside.

## Practical applications

The backend can serve a real online store, and its parts apply widely. The checkout saga fits any business that reserves a limited resource before payment: tickets, hotel rooms, flight seats, food orders or appointment slots. The outbox and idempotent consumers apply to any system that must publish events from a database reliably, such as banking, logistics and healthcare records. The pluggable payment gateway lets a business change provider, or offer several, without changing its order logic. The caching and indexing techniques apply to any read-heavy catalogue or content site.

## Limitations

- **Operational cost and complexity.** Seven services, Kafka, Redis and a registry are much more to run than one application; for a small store a modular monolith would be cheaper. Managed Kafka in particular is a large share of the estimated AWS cost.
- **Eventual consistency.** After payment, the order becomes PAID a moment later, not instantly; the client must poll or be notified.
- **No refunds or partial fulfilment.** A payment that arrives after an order expired is logged for manual refund rather than refunded automatically.
- **Measured on one machine.** The benchmarks ran on a laptop with the database alongside the service and one hot product; production numbers on separate servers with many products would differ.
- **AWS described, not run.** The deployment is designed and the images are built, but the AWS environment was not provisioned for this report, to avoid running costs.

## Suggestions for improvement

- Distributed tracing with OpenTelemetry, metrics dashboards and alerts.
- Circuit breakers (Resilience4j) on service calls, and a retry policy with idempotency keys.
- Refunds through the payment providers’ APIs, and a reconciliation job against provider reports.
- Search with Elasticsearch or OpenSearch for relevance ranking, typo tolerance and facets.
- Infrastructure as code (Terraform or AWS CDK) for the AWS environment, and contract tests between services.
- Testcontainers to run integration tests against real MySQL and Kafka in CI.

@chapter0 References

1. Spring, accessed 7 December 2026, VMware Tanzu, *Spring Boot Reference Documentation, version 3.3*, https://docs.spring.io/spring-boot/3.3/
2. Spring, accessed 7 December 2026, VMware Tanzu, *Spring Cloud Gateway Reference Documentation*, https://docs.spring.io/spring-cloud-gateway/reference/
3. Spring, accessed 7 December 2026, VMware Tanzu, *Spring Security: OAuth 2.0 Resource Server JWT*, https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
4. Spring, accessed 7 December 2026, VMware Tanzu, *Spring Framework: Cache Abstraction*, https://docs.spring.io/spring-framework/reference/integration/cache.html
5. Apache Software Foundation, accessed 7 December 2026, *Apache Kafka Documentation 3.8*, https://kafka.apache.org/documentation/
6. Oracle, accessed 7 December 2026, *MySQL 8.4 Reference Manual: Full-Text Search Functions*, https://dev.mysql.com/doc/refman/8.4/en/fulltext-search.html
7. Oracle, accessed 7 December 2026, *MySQL 8.4 Reference Manual: Multiple-Column Indexes and EXPLAIN ANALYZE*, https://dev.mysql.com/doc/refman/8.4/en/
8. Redis Ltd., accessed 7 December 2026, *Redis Documentation: SET, key expiry and caching patterns*, https://redis.io/docs/
9. Chris Richardson, accessed 7 December 2026, *Microservice Architecture patterns: Saga, Transactional Outbox, Idempotent Consumer, API Gateway*, https://microservices.io/patterns/
10. Chris Richardson, *Microservices Patterns: With Examples in Java*, Manning Publications, 2018.
11. Martin Kleppmann, *Designing Data-Intensive Applications*, O’Reilly Media, 2017.
12. Hector Garcia-Molina and Kenneth Salem, *Sagas*, Proceedings of the ACM SIGMOD International Conference on Management of Data, 1987.
13. M. Jones, J. Bradley and N. Sakimura, *JSON Web Token (JWT)*, RFC 7519, IETF, 2015.
14. M. Jones, *JSON Web Key (JWK)*, RFC 7517, IETF, 2015.
15. T. Lodderstedt, J. Bradley, A. Labunets and D. Fett, *Best Current Practice for OAuth 2.0 Security*, RFC 9700, IETF, 2025.
16. M. Nottingham, E. Wilde and S. Dalal, *Problem Details for HTTP APIs*, RFC 9457, IETF, 2023.
17. Razorpay, accessed 7 December 2026, *Payment Links API and Webhook Validation*, https://razorpay.com/docs/
18. Stripe, accessed 7 December 2026, *Checkout Sessions API and Webhook Signatures*, https://docs.stripe.com/
19. Amazon Web Services, accessed 7 December 2026, *AWS Elastic Beanstalk, Amazon RDS Multi-AZ, Amazon ElastiCache, Amazon MSK and Amazon VPC Security Groups documentation*, https://docs.aws.amazon.com/
20. Netflix Technology Blog, accessed 7 December 2026, *Netflix Eureka and Zuul*, https://github.com/Netflix/eureka
21. Scaler Neovarsity, class material, *Backend Project: Product Service (FakeStore API)*, instructor Naman Bhalla, 2023.
22. Anthropic, *Claude* (AI coding assistant), used for drafting code, tests, diagrams and text as acknowledged above, 2026.
