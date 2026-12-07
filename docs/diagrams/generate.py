"""Generates every diagram in docs/images as SVG.

    python3 docs/diagrams/generate.py

Standard library only, so the diagrams can be regenerated anywhere. The benchmark chart reads
benchmarks/results/*.txt (ApacheBench output) and plots the median of the recorded rounds.
"""
import glob
import os
import re
import statistics

from svg import Svg, LINE, MUTED, INK

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "docs", "images")


def out(name):
    return os.path.join(OUT, name)


# ------------------------------------------------------------------------- architecture
def architecture():
    s = Svg(1120, 720)
    s.text(560, 28, "System architecture", size=18, weight="bold")

    s.actor(80, 120, "Customer")
    s.text(80, 220, "web / mobile app", size=11, color=MUTED)
    s.actor(80, 300, "Admin")
    s.actor(80, 500, "Payment provider")
    s.text(80, 600, "Razorpay / Stripe", size=11, color=MUTED)

    gw = s.box(250, 290, 180, 120, "api-gateway", "edge",
               ["Spring Cloud Gateway", "routing · JWT check", "rate limit · request id"])
    s.path([(110, 170), (190, 170), (190, 330), (250, 330)])
    s.path([(110, 345), (250, 345)])
    s.path([(110, 545), (190, 545), (190, 380), (250, 380)])
    s.label(190, 255, "HTTPS /api/**", size=10)
    s.label(186, 470, "webhooks", size=10)

    s.box(510, 50, 230, 52, "service-registry", "infra", "Eureka")
    services = [("user-service", "auth · JWT · roles", "user_db"),
                ("product-service", "catalogue · search · stock", "product_db"),
                ("order-service", "cart · checkout saga", "order_db"),
                ("payment-service", "Razorpay · Stripe · mock", "payment_db"),
                ("notification-service", "emails from events", None)]
    ys = [130, 220, 310, 400, 490]
    for (name, sub, db), y in zip(services, ys):
        s.box(510, y, 230, 66, name, "service", sub)
        s.path([(430, 350), (470, 350), (470, y + 33), (510, y + 33)])
        if db:
            s.cylinder(820, y + 3, 130, 60, db, "MySQL 8")
            s.line(740, y + 33, 820, y + 33)
    s.label(470, 120, "lb://service", size=10)
    s.line(625, 102, 625, 130, dash="4 3", arrow=False)
    s.label(660, 120, "register / discover", size=10)

    s.cylinder(290, 470, 110, 64, "Redis", "cache · limits")
    s.line(340, 410, 340, 470, dash="4 3")
    s.path([(510, 260), (480, 260), (480, 445), (400, 490)], dash="4 3")
    s.path([(510, 523), (450, 523), (400, 515)], dash="4 3")

    s.box(820, 500, 130, 50, "SMTP", "external", "Mailpit locally")
    s.line(740, 523, 820, 523)

    s.rect(470, 610, 520, 60, fill="#fff3e0", stroke="#e65100")
    s.text(730, 635, "Apache Kafka", size=15, weight="bold", color="#e65100")
    s.text(730, 655, "user-events · order-events · payment-events · *.DLT", size=11, color=MUTED, mono=True)
    for x in (540, 600, 660, 720):
        s.line(x, 556, x, 610, dash="5 3", both=True)
    s.label(800, 590, "publish / consume (async)", size=10)

    s.text(1000, 140, "Legend", size=12, weight="bold", anchor="start")
    s.line(1000, 160, 1050, 160)
    s.text(1056, 164, "sync HTTP", size=11, anchor="start")
    s.line(1000, 182, 1050, 182, dash="5 3")
    s.text(1056, 186, "async / infra", size=11, anchor="start")
    s.save(out("architecture.svg"))


# ------------------------------------------------------------------------- use cases
def use_cases():
    s = Svg(1100, 700)
    s.text(550, 28, "Use case diagram", size=18, weight="bold")
    s.group(250, 50, 600, 630, "E-commerce backend")
    s.actor(110, 170, "Customer")
    s.actor(990, 150, "Admin")
    s.actor(990, 470, "Payment provider")
    s.actor(110, 520, "Scheduler")
    s.text(110, 620, "(timer)", size=11, color=MUTED)

    customer = ["Sign up", "Log in / refresh / log out", "Browse & search products", "Manage cart",
                "Check out", "Pay for order", "View / cancel own orders", "Receive email updates"]
    pos = {}
    for i, uc in enumerate(customer):
        y = 100 + i * 62
        s.usecase(430, y, uc, w=230)
        pos[uc] = (430, y)
        s.line(130, 210, 315, y, arrow=False, color="#7b8794", sw=1)
    admin = ["Manage products", "Manage categories", "Manage user roles", "View any order"]
    for i, uc in enumerate(admin):
        y = 120 + i * 62
        s.usecase(700, y, uc, w=200)
        s.line(970, 190, 800, y, arrow=False, color="#7b8794", sw=1)
    s.usecase(700, 470, "Confirm payment (webhook)", w=230)
    s.line(970, 510, 815, 470, arrow=False, color="#7b8794", sw=1)
    s.usecase(700, 600, "Expire unpaid orders", w=200)
    s.line(130, 560, 600, 600, arrow=False, color="#7b8794", sw=1)

    # include / extend
    s.line(430, 119 + 4 * 62 - 19, 430, 100 + 5 * 62 - 19, dash="5 3")
    s.label(470, 100 + 4 * 62 + 32, "«include»", size=10)
    s.path([(600, 465), (545, 100 + 5 * 62 + 4)], dash="5 3")
    s.label(600, 425, "«extend»", size=10)
    s.save(out("use-cases.svg"))


# ------------------------------------------------------------------------- class diagrams
def class_product():
    s = Svg(1180, 760)
    s.text(590, 28, "product-service: class diagram", size=18, weight="bold")
    base = s.uml_class(40, 60, "BaseModel", ["# id: Long", "# createdAt: Instant", "# updatedAt: Instant"],
                       stereotype="MappedSuperclass")
    prod = s.uml_class(40, 230, "Product", ["- title: String", "- description: String", "- price: BigDecimal",
                                           "- imageUrl: String", "- category: Category",
                                           "- stockQuantity: int", "- version: long"], stereotype="Entity")
    cat = s.uml_class(330, 270, "Category", ["- name: String", "- description: String"], stereotype="Entity")
    s.path([(130, 230), (130, base[1] + base[3])], marker="triangle")
    s.path([(370, 270), (370, 200), (230, 200), (230, base[1] + base[3] - 30), (base[0] + base[2], base[1] + base[3] - 30)],
           marker="triangle")
    s.line(prod[0] + prod[2], 320, 330, 320, arrow=True)
    s.label(282, 314, "N : 1", size=10)

    iface = s.uml_class(620, 60, "ProductService", [], [
        "+ getProductById(id): ProductResponseDto",
        "+ getAllProducts(pageable): PageResponse",
        "+ searchProducts(criteria, pageable): PageResponse",
        "+ createProduct(req): ProductResponseDto",
        "+ updateProduct(id, req): ProductResponseDto",
        "+ deleteProduct(id)"], stereotype="interface")
    self_ = s.uml_class(560, 330, "SelfProductService", ["- productRepository", "- categoryRepository"],
                        ["@Cacheable getProductById(id)", "@CacheEvict updateProduct(..)",
                         "@CacheEvict deleteProduct(id)"], stereotype="Service  product.source=db")
    fake = s.uml_class(900, 330, "FakeStoreProductService", ["- fakeStoreClient"], ["(proxies fakestoreapi.com)"],
                       stereotype="Service  product.source=fakestore")
    s.path([(self_[0] + 120, 330), (self_[0] + 120, 290), (iface[0] + 150, 290), (iface[0] + 150, iface[1] + iface[3])],
           dash="6 4", marker="triangle")
    s.path([(fake[0] + 120, 330), (fake[0] + 120, 290), (iface[0] + 300, 290), (iface[0] + 300, iface[1] + iface[3])],
           dash="6 4", marker="triangle")
    ctrl = s.uml_class(300, 380, "ProductController", ["- productService: ProductService"],
                       ["GET /products/{id}", "GET /products", "GET /products/search", "POST | PUT | DELETE (ADMIN)"],
                       stereotype="RestController")
    s.path([(ctrl[0] + ctrl[2], 420), (530, 420), (530, 300), (700, 300), (700, iface[1] + iface[3])], dash="2 3")
    s.label(615, 296, "uses", size=10)

    inv = s.uml_class(40, 560, "InventoryService", ["- productRepository", "- cacheManager"],
                      ["@Transactional reserve(items)", "@Transactional release(items)"], stereotype="Service")
    repo = s.uml_class(640, 560, "ProductRepository", [],
                       ["findWithCategoryById(id)", "findAll(spec, pageable)",
                        "decrementStock(id, qty): int", "incrementStock(id, qty): int"],
                       stereotype="JpaRepository")
    s.line(inv[0] + inv[2], 610, repo[0], 610)
    s.line(self_[0] + 100, self_[1] + self_[3], repo[0] + 60, repo[1])
    handler = s.uml_class(880, 560, "OrderEventHandler", ["- inventoryService", "- processedEventRepository"],
                          ["handle(OrderEvent)  // ORDER_CANCELLED"], stereotype="Service")
    s.path([(handler[0] + 60, handler[1] + handler[3]), (handler[0] + 60, 740), (130, 740),
            (130, inv[1] + inv[3])])
    s.label(500, 744, "releases stock of cancelled orders", size=10)
    s.save(out("class-product-service.svg"))


def class_user():
    s = Svg(1120, 640)
    s.text(560, 28, "user-service: class diagram", size=18, weight="bold")
    user = s.uml_class(40, 60, "User", ["- email: String", "- passwordHash: String", "- name: String",
                                       "- phone: String", "- enabled: boolean", "- roles: Set<Role>"],
                       stereotype="Entity")
    role = s.uml_class(40, 300, "Role", ["- name: String  // CUSTOMER, ADMIN"], stereotype="Entity")
    tok = s.uml_class(40, 420, "RefreshToken", ["- user: User", "- tokenHash: String  // SHA-256",
                                               "- expiresAt: Instant", "- revokedAt: Instant"],
                      ["+ isActive(now): boolean"], stereotype="Entity")
    s.line(100, user[1] + user[3], 100, 300)
    s.label(132, 285, "M : N", size=10)
    s.path([(tok[0] + tok[2], 470), (300, 470), (300, 120), (user[0] + user[2], 120)])
    s.label(330, 300, "N : 1", size=10)

    auth = s.uml_class(380, 60, "AuthService", ["- userRepository", "- refreshTokenRepository",
                                               "- passwordEncoder: BCrypt(12)", "- tokenService"],
                       ["+ signup(req): UserDto", "+ login(req): TokenResponseDto",
                        "+ refresh(token): TokenResponseDto", "+ logout(token)"], stereotype="Service")
    token = s.uml_class(380, 330, "TokenService", ["- jwtEncoder: JwtEncoder", "- properties: JwtProperties"],
                        ["+ createAccessToken(user): String"], stereotype="Service")
    s.line(480, auth[1] + auth[3], 480, 330)
    jwt = s.uml_class(380, 480, "JwtConfig", [], ["rsaKey(): RSAKey  // kid = thumbprint", "jwtEncoder()",
                                                  "jwtDecoder()"], stereotype="Configuration")
    s.line(480, token[1] + token[3], 480, 480)

    ac = s.uml_class(780, 60, "AuthController", [], ["POST /auth/signup", "POST /auth/login", "POST /auth/refresh",
                                                      "POST /auth/logout"], stereotype="RestController")
    uc = s.uml_class(780, 230, "UserController", [], ["GET /users/me", "GET /users/{id}  (ADMIN)",
                                                       "PUT /users/{id}/roles  (ADMIN)"], stereotype="RestController")
    jc = s.uml_class(780, 390, "JwksController", [], ["GET /.well-known/jwks.json"], stereotype="RestController")
    pub = s.uml_class(780, 500, "UserEventPublisher", ["- kafkaTemplate"],
                      ["@TransactionalEventListener", "onUserRegistered(event)"], stereotype="Component")
    s.line(780, 110, auth[0] + auth[2], 110)
    s.path([(auth[0] + auth[2], 200), (720, 200), (720, 535), (780, 535)], dash="5 3")
    s.label(735, 380, "USER_REGISTERED", size=10)
    s.path([(780, 420), (740, 420), (740, 560), (jwt[0] + jwt[2], 560)], dash="2 3")
    s.save(out("class-user-service.svg"))


def class_order():
    s = Svg(1200, 820)
    s.text(600, 28, "order-service: class diagram", size=18, weight="bold")
    cart = s.uml_class(40, 60, "Cart", ["- userId: Long", "- items: List<CartItem>"],
                       ["+ addItem(productId, qty)", "+ removeItem(productId)"], stereotype="Entity")
    ci = s.uml_class(40, 230, "CartItem", ["- productId: Long", "- quantity: int"], stereotype="Entity")
    s.path([(110, 230), (110, cart[1] + cart[3])], marker="diamond")
    s.label(140, 218, "1 : N", size=10)
    order = s.uml_class(300, 60, "Order", ["- userId: Long", "- userEmail: String", "- status: OrderStatus",
                                          "- totalAmount: BigDecimal", "- currency: String",
                                          "- shippingAddress: ShippingAddress", "- paymentId: String",
                                          "- paymentLink: String", "- items: List<OrderItem>", "- version: long"],
                        stereotype="Entity")
    oi = s.uml_class(300, 360, "OrderItem", ["- productId: Long", "- productTitle: String",
                                            "- unitPrice: BigDecimal", "- quantity: int"],
                     ["+ lineTotal(): BigDecimal"], stereotype="Entity")
    s.path([(400, 360), (400, order[1] + order[3])], marker="diamond")
    s.label(430, 348, "1 : N", size=10)
    st = s.uml_class(640, 60, "OrderStatus", ["PENDING_PAYMENT", "PAID", "PAYMENT_FAILED", "CANCELLED"],
                     stereotype="enumeration")
    addr = s.uml_class(640, 210, "ShippingAddress", ["- name, line1, line2", "- city, state", "- postalCode, phone"],
                       stereotype="Embeddable")
    s.line(order[0] + order[2], 110, 640, 110)
    s.line(order[0] + order[2], 240, 640, 240)
    ob = s.uml_class(900, 60, "OutboxEvent", ["- id: String", "- topic: String", "- messageKey: String",
                                             "- payload: String  // JSON", "- createdAt: Instant",
                                             "- publishedAt: Instant", "- attempts: int"], stereotype="Entity")

    osvc = s.uml_class(40, 520, "OrderService", ["- productClient", "- paymentClient", "- outboxService",
                                                "- transactionTemplate"],
                       ["+ checkout(customer, address): OrderDto", "+ markPaid(orderId, paymentId)",
                        "+ markPaymentFailed(orderId, reason)", "+ cancelByCustomer(orderId, ...)",
                        "+ expireUnpaid(cutoff): int"], stereotype="Service")
    pc = s.uml_class(470, 520, "ProductClient", ["- restClient  // lb://product-service"],
                     ["+ getProduct(id)", "+ reserveStock(req, token)", "+ releaseStock(req, token)"],
                     stereotype="Component")
    pay = s.uml_class(470, 690, "PaymentClient", ["- restClient  // lb://payment-service"],
                      ["+ createPayment(req, token)"], stereotype="Component")
    osv = s.uml_class(820, 400, "OutboxService", [], ["@Transactional(MANDATORY)", "enqueue(topic, key, payload)"],
                      stereotype="Service")
    opub = s.uml_class(820, 540, "OutboxPublisher", ["- kafkaTemplate"],
                       ["@Scheduled publishPending()  // SKIP LOCKED"], stereotype="Component")
    lis = s.uml_class(820, 690, "PaymentEventListener", [], ["@KafkaListener payment-events"],
                      stereotype="Component")
    s.line(osvc[0] + osvc[2], 560, 470, 560)
    s.path([(osvc[0] + osvc[2], 640), (440, 640), (440, 720), (470, 720)])
    s.path([(osvc[0] + osvc[2], 535), (455, 535), (455, 505), (790, 505), (790, 450), (820, 450)])
    s.line(950, 460, 950, ob[1] + ob[3])
    s.line(950, opub[1], 950, osv[1] + osv[3], dash="5 3", arrow=False)
    s.path([(lis[0] + 100, lis[1] + lis[3]), (lis[0] + 100, 800), (120, 800), (120, osvc[1] + osvc[3])], dash="5 3")
    s.label(500, 796, "markPaid / markPaymentFailed", size=10)
    s.save(out("class-order-service.svg"))


def class_payment():
    s = Svg(1150, 640)
    s.text(575, 28, "payment-service: class diagram (Strategy pattern)", size=18, weight="bold")
    gw = s.uml_class(380, 60, "PaymentGateway", [], ["+ name(): String",
                                                    "+ createLink(payment, email, name): GatewayLink",
                                                    "+ parseWebhook(headers, body): WebhookOutcome"],
                     stereotype="interface")
    r = s.uml_class(60, 250, "RazorpayPaymentGateway", [], ["Payment Links API", "X-Razorpay-Signature (HMAC)"])
    st = s.uml_class(420, 250, "StripePaymentGateway", [], ["Checkout Sessions API", "Stripe-Signature t=..,v1=.."])
    m = s.uml_class(780, 250, "MockPaymentGateway", [], ["hosted test page", "for local runs"])
    for c in (r, st, m):
        s.path([(c[0] + c[2] / 2, c[1]), (c[0] + c[2] / 2, 220), (gw[0] + gw[2] / 2, 220),
                (gw[0] + gw[2] / 2, gw[1] + gw[3])], dash="6 4", marker="triangle")
    reg = s.uml_class(840, 60, "PaymentGatewayRegistry", ["- gateways: Map<String, PaymentGateway>"],
                      ["+ active(): PaymentGateway", "+ byName(name): PaymentGateway"], stereotype="Component")
    s.line(840, 110, gw[0] + gw[2], 110, dash="2 3")
    svc = s.uml_class(60, 390, "PaymentService", ["- paymentRepository", "- gateways", "- outboxService"],
                      ["+ createPayment(req, userId): PaymentDto  // idempotent per order",
                       "+ handleWebhook(gateway, headers, body)",
                       "+ applyOutcome(gateway, ref, status, reason)"], stereotype="Service")
    pay = s.uml_class(640, 390, "Payment", ["- orderId: Long  (unique)", "- userId: Long", "- amount: BigDecimal",
                                           "- currency: String", "- status: PaymentStatus", "- gateway: String",
                                           "- gatewayReference: String", "- paymentLink: String",
                                           "- failureReason: String"], stereotype="Entity")
    ps = s.uml_class(960, 400, "PaymentStatus", ["CREATED", "SUCCEEDED", "FAILED"], stereotype="enumeration")
    s.line(svc[0] + svc[2], 440, 640, 440)
    s.line(pay[0] + pay[2], 440, 960, 440)
    s.path([(200, 390), (200, 360), (900, 360), (900, reg[1] + reg[3])], dash="2 3")
    s.save(out("class-payment-service.svg"))


# ------------------------------------------------------------------------- ER diagrams
def er_diagrams():
    s = Svg(1180, 640)
    s.text(590, 28, "Database schemas (one MySQL schema per service)", size=18, weight="bold")

    s.group(20, 45, 560, 270, "user_db")
    u = s.table(40, 75, "users", [("id", "BIGINT", "PK"), ("email", "VARCHAR(255)", "UK"),
                                  ("password_hash", "VARCHAR(255)", ""), ("name", "VARCHAR(100)", ""),
                                  ("phone", "VARCHAR(20)", ""), ("enabled", "BIT", ""),
                                  ("created_at", "TIMESTAMP", "")], w=250)
    ur = s.table(330, 75, "user_roles", [("user_id", "BIGINT", "PK,FK"), ("role_id", "BIGINT", "PK,FK")], w=220)
    r = s.table(330, 160, "roles", [("id", "BIGINT", "PK"), ("name", "VARCHAR(50)", "UK")], w=220)
    rt = s.table(40, 232, "refresh_tokens", [("id", "BIGINT", "PK"), ("user_id", "BIGINT", "FK"),
                                             ("token_hash", "VARCHAR(64)", "UK")], w=250)
    s.line(290, 100, 330, 100, arrow=False)
    s.label(310, 96, "1:N", size=9)
    s.line(440, 129, 440, 160, arrow=False)
    s.label(458, 150, "N:1", size=9)

    s.group(600, 45, 560, 270, "product_db")
    c = s.table(620, 75, "categories", [("id", "BIGINT", "PK"), ("name", "VARCHAR(100)", "UK"),
                                        ("description", "VARCHAR(500)", "")], w=230)
    p = s.table(890, 75, "products", [("id", "BIGINT", "PK"), ("title", "VARCHAR(255)", "FT"),
                                      ("description", "VARCHAR(2000)", "FT"), ("price", "DECIMAL(12,2)", "IX"),
                                      ("image_url", "VARCHAR(1000)", ""), ("category_id", "BIGINT", "FK"),
                                      ("stock_quantity", "INT", ""), ("version", "BIGINT", "")], w=250)
    pe = s.table(620, 185, "processed_events", [("event_id", "VARCHAR(36)", "PK"),
                                                ("processed_at", "TIMESTAMP", "")], w=230)
    s.line(850, 100, 890, 100, arrow=False)
    s.label(870, 96, "1:N", size=9)

    s.group(20, 335, 760, 270, "order_db")
    ca = s.table(40, 365, "carts", [("id", "BIGINT", "PK"), ("user_id", "BIGINT", "UK")], w=170)
    cit = s.table(40, 450, "cart_items", [("id", "BIGINT", "PK"), ("cart_id", "BIGINT", "FK"),
                                          ("product_id", "BIGINT", ""), ("quantity", "INT", "")], w=170)
    o = s.table(240, 365, "orders", [("id", "BIGINT", "PK"), ("user_id", "BIGINT", "IX"),
                                     ("status", "VARCHAR(20)", "IX"), ("total_amount", "DECIMAL(12,2)", ""),
                                     ("ship_* (7 cols)", "VARCHAR", ""), ("payment_id", "VARCHAR(100)", ""),
                                     ("version", "BIGINT", "")], w=250)
    oi = s.table(520, 365, "order_items", [("id", "BIGINT", "PK"), ("order_id", "BIGINT", "FK"),
                                           ("product_id", "BIGINT", ""), ("product_title", "VARCHAR(255)", ""),
                                           ("unit_price", "DECIMAL(12,2)", ""), ("quantity", "INT", "")], w=240)
    ob = s.table(240, 524, "outbox_events", [("id", "VARCHAR(36)", "PK"), ("published_at", "TIMESTAMP", "IX")], w=250)
    s.line(125, 415, 125, 450, arrow=False)
    s.label(143, 438, "1:N", size=9)
    s.line(490, 390, 520, 390, arrow=False)
    s.label(505, 386, "1:N", size=9)

    s.group(800, 335, 360, 270, "payment_db")
    pa = s.table(820, 365, "payments", [("id", "BIGINT", "PK"), ("order_id", "BIGINT", "UK"),
                                        ("user_id", "BIGINT", ""), ("amount", "DECIMAL(12,2)", ""),
                                        ("status", "VARCHAR(20)", ""), ("gateway", "VARCHAR(20)", ""),
                                        ("gateway_reference", "VARCHAR(100)", "UK")], w=320)
    s.table(820, 524, "outbox_events", [("id", "VARCHAR(36)", "PK"), ("published_at", "TIMESTAMP", "IX")], w=320)
    s.text(590, 628, "PK primary key · FK foreign key · UK unique · IX index · FT FULLTEXT. "
                     "Cross-service ids (user_id, product_id, order_id) are plain columns: no FK across databases.",
           size=10.5, color=MUTED)
    s.save(out("er-diagram.svg"))


# ------------------------------------------------------------------------- sequence diagrams
def sequence(name, title, participants, messages, width=1180, notes=()):
    gap = (width - 120) / (len(participants) - 1)
    xs = {p: 60 + i * gap for i, p in enumerate(participants)}
    height = 120 + len(messages) * 34 + 40
    s = Svg(width, height)
    s.text(width / 2, 28, title, size=18, weight="bold")
    for p in participants:
        w = max(110, len(p) * 7.5 + 16)
        s.box(xs[p] - w / 2, 45, w, 34, p, "service" if "service" in p or "gateway" in p else "external", size=12)
        s.line(xs[p], 79, xs[p], height - 20, dash="4 4", arrow=False, color="#9aa5b1", sw=1)
    y = 110
    for m in messages:
        if m[0] == "note":
            s.rect(70, y - 16, width - 140, 24, fill="#fffde7", stroke="#d4c000", rx=3, sw=1)
            s.text(width / 2, y + 1, m[1], size=11, color=INK, italic=True)
        else:
            a, b, label = m[0], m[1], m[2]
            dashed = len(m) > 3 and m[3] == "reply"
            if a == b:
                s.path([(xs[a], y - 6), (xs[a] + 40, y - 6), (xs[a] + 40, y + 8), (xs[a] + 4, y + 8)])
                s.text(xs[a] + 46, y + 3, label, size=11, anchor="start")
            else:
                s.line(xs[a], y, xs[b] - (4 if xs[b] > xs[a] else -4), y, dash="5 4" if dashed else None)
                mid = (xs[a] + xs[b]) / 2
                s.label(mid, y - 5, label, size=11, color=INK)
        y += 34
    s.save(out(name))


def checkout_sequence():
    C, G, O, P, Y, K, PP = ("Customer", "api-gateway", "order-service", "product-service", "payment-service",
                            "Kafka", "Payment provider")
    sequence("seq-checkout.svg", "Checkout saga: reserve stock, create order, take payment",
             [C, G, O, P, Y, K, PP], [
                 (C, G, "POST /api/orders/checkout (JWT)"),
                 (G, O, "POST /orders/checkout"),
                 (O, O, "read cart"),
                 (O, P, "GET /products/{id} (prices)"),
                 (O, P, "POST /internal/inventory/reserve"),
                 (P, O, "204 reserved (all-or-nothing)", "reply"),
                 (O, O, "TX: save order PENDING_PAYMENT + outbox ORDER_PLACED; clear cart"),
                 (O, Y, "POST /internal/payments"),
                 (Y, PP, "create payment link"),
                 (PP, Y, "link url + reference", "reply"),
                 (Y, O, "paymentId, paymentLink", "reply"),
                 (O, C, "201 order + paymentLink", "reply"),
                 ("note", "Customer pays on the provider's hosted page"),
                 (PP, Y, "webhook (HMAC signed)"),
                 (Y, Y, "verify signature; TX: SUCCEEDED + outbox"),
                 (Y, K, "PAYMENT_SUCCEEDED"),
                 (K, O, "payment-events"),
                 (O, O, "TX: order PAID + outbox ORDER_CONFIRMED"),
                 (O, K, "ORDER_CONFIRMED -> notification-service emails customer"),
                 ("note", "On PAYMENT_FAILED / expiry: ORDER_CANCELLED -> product-service releases stock"),
             ])


def cache_sequence():
    sequence("seq-product-cache.svg", "Product read path with Redis cache-aside",
             ["Client", "api-gateway", "ProductController", "SelfProductService", "Redis", "MySQL"], [
                 ("Client", "api-gateway", "GET /api/products/42"),
                 ("api-gateway", "ProductController", "GET /products/42"),
                 ("ProductController", "SelfProductService", "getProductById(42)"),
                 ("SelfProductService", "Redis", "GET products::42  (@Cacheable)"),
                 ("note", "cache hit"),
                 ("Redis", "SelfProductService", "JSON product", "reply"),
                 ("note", "cache miss"),
                 ("Redis", "SelfProductService", "nil", "reply"),
                 ("SelfProductService", "MySQL", "SELECT p.*, c.* ... WHERE p.id = 42"),
                 ("MySQL", "SelfProductService", "row", "reply"),
                 ("SelfProductService", "Redis", "SET products::42 (TTL 10 min)"),
                 ("SelfProductService", "Client", "200 ProductResponseDto", "reply"),
                 ("note", "update / delete / stock change: evict products::42 after commit"),
             ], width=1100)


# ------------------------------------------------------------------------- state machine
def order_states():
    s = Svg(900, 380)
    s.text(450, 28, "Order status transitions", size=18, weight="bold")
    s.add('<circle cx="60" cy="190" r="10" fill="#1f2933"/>')
    s.box(130, 160, 200, 60, "PENDING_PAYMENT", "service", size=13)
    s.box(560, 50, 200, 56, "PAID", "data", size=13)
    s.box(560, 162, 200, 56, "PAYMENT_FAILED", "infra", size=13)
    s.box(560, 274, 200, 56, "CANCELLED", "external", size=13)
    s.line(70, 190, 130, 190)
    s.label(100, 178, "checkout", size=10)
    s.path([(330, 175), (450, 78), (560, 78)])
    s.label(430, 100, "PAYMENT_SUCCEEDED", size=10)
    s.line(330, 190, 560, 190)
    s.label(445, 184, "PAYMENT_FAILED", size=10)
    s.path([(330, 205), (450, 302), (560, 302)])
    s.label(420, 285, "customer cancel / 30 min expiry", size=10)
    s.text(660, 125, "emits ORDER_CONFIRMED", size=10, color=MUTED)
    s.text(660, 237, "emits ORDER_CANCELLED (stock released)", size=10, color=MUTED)
    s.text(660, 349, "emits ORDER_CANCELLED (stock released)", size=10, color=MUTED)
    s.save(out("order-states.svg"))


# ------------------------------------------------------------------------- events
def kafka_topics():
    s = Svg(1050, 420)
    s.text(525, 28, "Event flow over Kafka", size=18, weight="bold")
    s.box(40, 70, 190, 56, "user-service", "service")
    s.box(40, 180, 190, 56, "order-service", "service", "via outbox")
    s.box(40, 290, 190, 56, "payment-service", "service", "via outbox")
    topics = [("user-events", 98, "USER_REGISTERED"),
              ("order-events", 208, "ORDER_PLACED · ORDER_CONFIRMED · ORDER_CANCELLED"),
              ("payment-events", 318, "PAYMENT_SUCCEEDED · PAYMENT_FAILED")]
    for name, y, types in topics:
        s.rect(330, y - 24, 300, 48, fill="#fff3e0", stroke="#e65100")
        s.text(480, y - 3, name, size=14, weight="bold", color="#e65100", mono=True)
        s.text(480, y + 14, types, size=9.5, color=MUTED)
        s.line(230, y, 330, y)
    s.box(780, 70, 220, 56, "notification-service", "service", "emails; retries → *.DLT")
    s.box(780, 180, 220, 56, "product-service", "service", "ORDER_CANCELLED → release stock")
    s.box(780, 290, 220, 56, "order-service", "service", "PAID / PAYMENT_FAILED")
    s.line(630, 98, 780, 98)
    s.line(630, 208, 780, 110)
    s.line(630, 208, 780, 208)
    s.line(630, 318, 780, 318)
    s.text(525, 395, "Delivery is at-least-once: consumers de-duplicate by eventId "
                     "(MySQL processed_events, Redis SET NX, or status checks).", size=11, color=MUTED)
    s.save(out("kafka-events.svg"))


# ------------------------------------------------------------------------- AWS
def aws():
    s = Svg(1180, 760)
    s.text(590, 28, "Proposed AWS deployment", size=18, weight="bold")
    s.actor(60, 330, "Users")
    s.box(140, 330, 120, 50, "Route 53", "external", "DNS", size=12)
    s.line(85, 352, 140, 352)
    s.group(290, 50, 870, 690, "AWS Region (ap-south-1) · VPC 10.0.0.0/16", color="#ff9900")
    for i, az in enumerate(("Availability Zone A", "Availability Zone B")):
        x = 310 + i * 425
        s.group(x, 80, 410, 645, az, color="#7b8794")
        s.rect(x + 12, 110, 386, 110, fill="#e8f5e9", stroke="#2e7d32", rx=6, dash="4 3", sw=1)
        s.text(x + 22, 128, "Public subnet", size=11, anchor="start", weight="bold", color="#2e7d32")
        s.box(x + 30, 140, 150, 60, "ALB node", "edge", "sg-alb: 443 from 0.0.0.0/0", size=12)
        s.box(x + 220, 140, 150, 60, "NAT gateway", "external", "outbound only", size=12)
        s.rect(x + 12, 235, 386, 245, fill="#e3f2fd", stroke="#1565c0", rx=6, dash="4 3", sw=1)
        s.text(x + 22, 253, "Private app subnet", size=11, anchor="start", weight="bold", color="#1565c0")
        s.box(x + 30, 270, 340, 110, "Elastic Beanstalk / ECS on EC2", "service",
              ["Auto Scaling group (min 1 per AZ)", "api-gateway · user · product · order",
               "payment · notification", "Eureka peer (one per AZ)"], size=12)
        s.text(x + 200, 455, "sg-app: 8080-8085 from sg-alb and sg-app only", size=10.5, color=MUTED)
        s.rect(x + 12, 495, 386, 220, fill="#fff3e0", stroke="#e65100", rx=6, dash="4 3", sw=1)
        s.text(x + 22, 513, "Private data subnet", size=11, anchor="start", weight="bold", color="#e65100")
        s.cylinder(x + 30, 525, 110, 70, "RDS MySQL", "primary" if i == 0 else "standby")
        s.cylinder(x + 150, 525, 110, 70, "ElastiCache", "Redis")
        s.cylinder(x + 270, 525, 110, 70, "Amazon MSK", "Kafka broker")
        s.text(x + 200, 625, "sg-data: 3306 / 6379 / 9092 from sg-app only", size=10.5, color=MUTED)
        s.text(x + 200, 650, "no internet route", size=10.5, color=MUTED)
        s.line(x + 105, 200, x + 105, 270)
        s.line(x + 85, 380, x + 85, 525)
        s.line(x + 205, 380, x + 205, 525)
        s.line(x + 325, 380, x + 325, 525)
    s.path([(260, 355), (300, 355), (300, 170), (340, 170)])
    s.path([(745, 560), (770, 560)], dash="4 3", arrow=False)
    s.label(757, 585, "Multi-AZ sync", size=9)
    s.box(20, 520, 250, 200, "Shared services", "external",
          ["ECR: container images", "Secrets Manager: DB, JWT,", "  Razorpay / Stripe keys",
           "CloudWatch: logs, metrics, alarms", "SES: transactional email", "ACM: TLS certificate"], size=12)
    s.save(out("aws-deployment.svg"))


# ------------------------------------------------------------------------- process / CI
def dev_process():
    s = Svg(980, 360)
    s.text(490, 28, "Project development process (one iteration per service or feature)", size=17, weight="bold")
    steps = [("Requirements", "user stories, APIs"), ("Design", "HLD, LLD, schema"),
             ("Implement", "Spring Boot service"), ("Test", "unit, slice, integration"),
             ("Integrate", "E2E smoke, Docker"), ("Measure", "benchmarks, EXPLAIN"),
             ("Optimise", "cache, indexes")]
    x = 30
    for i, (t, sub) in enumerate(steps):
        s.box(x, 120, 120, 70, t, "service", sub, size=13)
        if i < len(steps) - 1:
            s.line(x + 120, 155, x + 135, 155)
        x += 135
    s.path([(x - 75, 190), (x - 75, 280), (90, 280), (90, 190)], dash="6 4")
    s.label(490, 285, "next iteration: commit, push, CI build", size=12)
    s.save(out("dev-process.svg"))


def ci_cd():
    s = Svg(1100, 260)
    s.text(550, 28, "CI/CD pipeline", size=18, weight="bold")
    s.box(20, 90, 150, 70, "git push / PR", "external", "GitHub", size=13)
    s.box(210, 90, 190, 70, "Build & test", "service", ["GitHub Actions", "./mvnw verify"], size=13)
    s.box(440, 90, 190, 70, "Docker images", "service", ["matrix: 7 services", "Buildx + layer cache"], size=13)
    s.box(670, 90, 190, 70, "Push to ECR", "infra", "proposed", size=13)
    s.box(900, 90, 180, 70, "Deploy", "infra", ["Beanstalk / ECS", "rolling update"], size=13)
    for a, b in ((170, 210), (400, 440), (630, 670), (860, 900)):
        s.line(a, 125, b, 125)
    s.text(325, 200, "implemented in .github/workflows/ci.yml", size=11, color=MUTED)
    s.text(780, 200, "described in the report; needs AWS credentials", size=11, color=MUTED)
    s.save(out("ci-cd.svg"))


# ------------------------------------------------------------------------- benchmark chart
def parse_ab(path):
    text = open(path).read()
    rps = float(re.search(r"Requests per second:\s+([\d.]+)", text).group(1))
    p95 = float(re.search(r"^\s*95%\s+(\d+)", text, re.M).group(1))
    p50 = float(re.search(r"^\s*50%\s+(\d+)", text, re.M).group(1))
    p99 = float(re.search(r"^\s*99%\s+(\d+)", text, re.M).group(1))
    return rps, p50, p95, p99


def benchmark_results():
    scenarios = ["product-by-id", "text-search", "category-price-filter"]
    results = {}
    for label in ("baseline", "optimised"):
        for sc in scenarios:
            files = sorted(glob.glob(os.path.join(ROOT, "benchmarks", "results", f"{label}-r*-{sc}.txt")))
            rows = [parse_ab(f) for f in files]
            if rows:
                results[(label, sc)] = tuple(statistics.median(col) for col in zip(*rows)) + (len(rows),)
    return scenarios, results


def benchmark_chart():
    scenarios, results = benchmark_results()
    if not results:
        return
    s = Svg(1100, 430)
    s.text(550, 28, "Product-service before and after optimisation (median of rounds, 10,000 requests, 20 concurrent)",
           size=15, weight="bold")
    names = {"product-by-id": "GET /products/{id}", "text-search": "search ?q=speaker",
             "category-price-filter": "category + price filter"}

    def panel(x0, title, idx, unit, better):
        s.text(x0 + 240, 70, title, size=14, weight="bold")
        s.text(x0 + 460, 88, better, size=11, color=MUTED, anchor="end")
        vmax = max(results[(l, sc)][idx] for l in ("baseline", "optimised") for sc in scenarios)
        base_y, h = 360, 230
        for i, sc in enumerate(scenarios):
            gx = x0 + 30 + i * 160
            for j, (label, color) in enumerate((("baseline", "#90a4ae"), ("optimised", "#1565c0"))):
                v = results[(label, sc)][idx]
                bh = h * v / vmax
                bx = gx + j * 55
                s.rect(bx, base_y - bh, 48, bh, fill=color, stroke=color, rx=2, sw=1)
                s.text(bx + 24, base_y - bh - 6, f"{v:,.0f}", size=11)
            s.text(gx + 51, base_y + 20, names[sc], size=11)
        s.line(x0 + 20, base_y, x0 + 500, base_y, arrow=False)
        s.text(x0 + 20, 88, unit, size=11, color=MUTED, anchor="start")

    panel(20, "Throughput", 0, "requests / second", "higher is better")
    panel(570, "95th percentile latency", 2, "milliseconds", "lower is better")
    s.rect(420, 395, 14, 14, fill="#90a4ae", stroke="#90a4ae", rx=2)
    s.text(440, 407, "baseline", size=12, anchor="start")
    s.rect(540, 395, 14, 14, fill="#1565c0", stroke="#1565c0", rx=2)
    s.text(560, 407, "optimised (Redis cache, FULLTEXT + composite index, fetch join)", size=12, anchor="start")
    s.save(out("benchmark.svg"))


def main():
    os.makedirs(OUT, exist_ok=True)
    for fn in (architecture, use_cases, class_product, class_user, class_order, class_payment, er_diagrams,
               checkout_sequence, cache_sequence, order_states, kafka_topics, aws, dev_process, ci_cd,
               benchmark_chart):
        fn()
    print("\n".join(sorted(os.listdir(OUT))))


if __name__ == "__main__":
    main()
