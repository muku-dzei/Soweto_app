# Soweto Java shared server

This is the connected Android application's Java 17 backend. It runs on your own computer, with a persistent SQLite database and no paid cloud service. It is independent of the older `marketplace-server/` Node experiment.

The server handles Customer, Seller and Administrator accounts; private drafts and owned listing CRUD; shared photos; atomic simulated checkout; customer/vendor orders and fulfilment; completed-purchase reviews; seller verification; categories; and administration events. Prices are stored in integer ngwee and returned as ZMW decimal prices for compatibility with Android entities. Checkout never transfers money.

## Build and run

From the repository root:

```bash
bash ./gradlew :server:test :server:installDist
export MARKET_DB="$PWD/server/data/marketplace.sqlite"
export MARKET_HOST=0.0.0.0
export MARKET_PORT=8080
server/build/install/server/bin/server
```

The repository's Gradle 9.6 daemon is configured for JDK 25. Server classes compile with `--release 17`; the generated distribution runs on Java 17 or later. The application distribution includes its SQLite and Gson dependency jars. The server itself does not need Android SDK files at runtime.

In the prepared cloud workspace, use the installed tools to build offline:

```bash
env JAVA_HOME=/workspace/toolchains/jdk-25.0.5.0.3 \
  GRADLE_USER_HOME=/workspace/.gradle \
  ANDROID_HOME=/workspace/toolchains/android-sdk \
  /workspace/toolchains/gradle-9.6.0/bin/gradle --offline \
  :server:test :server:installDist
```

Configuration is read from environment variables:

| Variable | Default / meaning |
|---|---|
| `MARKET_HOST` | `127.0.0.1`; use `0.0.0.0` to accept a phone on the local network |
| `MARKET_PORT` | `8080` |
| `MARKET_DB` | `data/marketplace.sqlite`, relative to the process working directory |
| `MARKET_ADMIN_EMAIL` | Optional initial administrator email |
| `MARKET_ADMIN_PASSWORD` | Optional initial administrator password, at least 8 characters |

Both administrator variables must be present together. There is no shipped administrator password and public registration always rejects ADMIN. To initialize the administrator, set the email and read a password interactively before starting:

```bash
export MARKET_ADMIN_EMAIL='your-admin@example.com'
read -r -s -p 'Initial administrator password: ' MARKET_ADMIN_PASSWORD
export MARKET_ADMIN_PASSWORD
server/build/install/server/bin/server
```

Bootstrap creates the account only if the configured email is absent. It refuses to promote an existing Customer or Seller, and never resets an existing administrator password. The persisted administrator can sign in on subsequent starts without these bootstrap variables. Keep the same database path to retain accounts, tokens, images and orders; stop the process before copying the database for a backup.

Check `http://localhost:8080/health`. An Android emulator running on the server computer uses `http://10.0.2.2:8080/`; a physical phone uses the computer's LAN address, for example `http://192.168.1.10:8080/`. Both devices must reach the same server. Local HTTP is supported by Android's debug connection configuration; a public deployment needs HTTPS termination. Public hosting/deployment is outside this deliverable.

## API contract

All routes below start with `/api/v1`. Authenticated requests use `Authorization: Bearer <token>`. JSON errors have a non-2xx HTTP status and `{ "message": "..." }`. Sessions expire after seven days and survive a server restart. Passwords use salted PBKDF2-HMAC-SHA256; the database stores session token digests. Account responses never contain password salts/hashes.

| Method and path | Response / behavior |
|---|---|
| `POST /auth/register` | `{role,email,password,displayName,storeName}` → 201 `{token,account}`; CUSTOMER or SELLER only |
| `POST /auth/login` | `{role,email,password}` → `{token,account}` |
| `GET /auth/me` | Raw sanitized account object |
| `POST /auth/logout` | Revokes the presented token; `{message}` |
| `GET /catalog` | `{products,categories}`; positive-stock, published LIVE/LOW_STOCK products |
| `GET /products/mine` | Raw array of the signed-in Seller's products, including drafts |
| `GET /products/{id}` | Raw product; private/unavailable products are visible only to their owner |
| `POST /products` | Product-compatible JSON → 201 raw product; owner comes from the token |
| `PUT /products/{id}` | Full editable product fields → raw product; owned Seller only |
| `DELETE /products/{id}` | Owned Seller only; `{message}` |
| `POST /images` | Seller `{base64,mimeType}` → 201 `{imageUrl:"/api/v1/images/{id}"}` |
| `GET /images/{id}` | Public image bytes, PNG/JPEG/WebP; maximum upload 2 MiB decoded |
| `POST /orders` | Customer order request → 201 `{order,items}`; authoritative prices and stock |
| `GET /orders` | `{orders,items}` scoped to the Customer's purchases or Seller's own items |
| `PUT /order-items/{id}/status` | Owned Seller `{status}` → updated raw item |
| `GET /reviews?productId={id}` | Raw review array |
| `POST /reviews` | Customer `{orderItemId,rating,comment}` → 201 raw review |
| `GET /vendors/{id}` | Public `{accountId,displayName,storeName,verified}`; no email |
| `GET /admin/overview` | Admin `{accounts,categories,events,products}` |
| `PUT /admin/sellers/{id}/verification` | Admin `{verified}` → sanitized account |
| `POST /admin/categories` | Admin `{name}` → 201 raw category |
| `DELETE /admin/categories/{id}` | Admin; `{message}` |

Product fields match Android `ProductEntity`, with `priceUnit` one of `piece`, `kg`, `bag`, `litre` (default `piece`). Currency is ZMW. The server derives seller identity/name and timestamps; client-supplied ratings and engagement totals are ignored. Verification is an information badge and does not prevent unverified Sellers from publishing. Blank images are allowed; shared image paths and HTTPS URLs are supported. A device-only `content://` or `file://` path must be uploaded first.

Opening hour is 0–23 and closing hour is 1–24, with closing strictly after opening; `24` means midnight at the end of the day.

On a product update, send optional `expectedUpdatedAt` equal to the timestamp returned when the edit form was loaded. If another edit or checkout changed that listing, the server returns 409 instead of restoring outdated stock. Refresh the product and let the Seller review current inventory before retrying. Server revision timestamps advance strictly on edits and stock deductions, including writes within the same millisecond. Numeric literals are bounded in length, precision and exponent before arithmetic.

Order requests contain `items:[{productId,quantity}]`, `fulfillmentMethod` (`PICKUP` or `DELIVERY`), `deliveryAddress`, `sellerNotes`, and `paymentMethod` (`CASH_SIMULATED` or `MOBILE_MONEY_SIMULATED`). Delivery requires an address and adds 2500 ngwee; pickup adds zero. Repeated product IDs are merged. A failed item rolls back the entire checkout. Supply a unique `requestId` in the body or `Idempotency-Key` header for safe retries: the same Customer/key/payload returns the original order, while changing the payload with the same key returns 409. Replays remain safe across server restarts. Different Customers have separate key namespaces.

Status transitions are `PLACED → ACCEPTED → READY → COMPLETED`; repeating the current status is safe, skipping/reversing transitions returns 409. Customer order status reflects the least advanced child item. A Seller receives only their own order items. Reviews require the purchasing Customer and a completed item, with rating 1–5 and a comment; a second review for the same Customer/product returns 409. Product ratings are calculated from real submitted reviews.

## Persistence and concurrency

`MarketplaceStore` uses prepared statements, foreign keys, WAL mode and normalized relational tables. A synchronized JDBC connection serializes requests within the process. Checkout uses `BEGIN IMMEDIATE` and conditional stock updates, preventing two clients from buying the same final unit. Order item titles/prices are immutable purchase snapshots. Deleting a listing hides a tombstone while retaining its order/review references. Categories are managed taxonomy labels; removing a category does not erase historical listing category text. Seed categories are created once and administrator deletions survive restarts.

| Table | Purpose |
|---|---|
| `accounts`, `sessions` | Role-bound identities, hashed passwords and expiring session digests |
| `products`, `categories` | Owned inventory, units, integer prices, drafts and taxonomy |
| `orders`, `order_items` | Customer orders, vendor-owned lines and status snapshots |
| `order_requests` | Customer-scoped idempotent checkout keys and request fingerprints |
| `reviews` | Completed purchases with a unique Customer/product constraint |
| `images` | Shared MIME-checked image bytes and upload ownership |
| `activity_events` | Account, listing, order, review and administrator events |

```mermaid
erDiagram
  accounts ||--o{ sessions : authenticates
  accounts ||--o{ products : owns
  accounts ||--o{ orders : purchases
  orders ||--|{ order_items : contains
  products ||--o{ order_items : snapshots
  accounts ||--o{ order_items : fulfils
  order_items ||--o{ reviews : permits
  accounts ||--o{ images : uploads
  orders ||--o| order_requests : deduplicates
  accounts ||--o{ activity_events : performs
```

## Verification

`MarketplaceServerTest` performs real HTTP calls against temporary SQLite databases. It covers two distinct client checkouts competing for one stock unit, rollback, authoritative totals, restart persistence, idempotent retries, role/owner rejection, private drafts, per-vendor fulfilment and customer aggregation, completed-purchase reviews, configured administrator permissions, category/verification events, and image sharing/limits. `ServerContractTest` verifies sanitized registration at the HTTP boundary. No paid service or mocked database is needed.

This is a local academic application service, not a deployed identity/payment platform. Password recovery and real payment processing are not implemented.

## Windows PowerShell

Build from the repository root with Gradle JDK 25:

```powershell
.\gradlew.bat :server:installDist
$env:MARKET_HOST = "0.0.0.0"
$env:MARKET_PORT = "8080"
$env:MARKET_DB = "$PWD\server\data\marketplace.sqlite"
$env:MARKET_ADMIN_EMAIL = "your-admin@example.com"
$adminSecret = Read-Host "Initial administrator password" -AsSecureString
$env:MARKET_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new("", $adminSecret).Password
.\server\build\install\server\bin\server.bat
```

The prebuilt server distribution can be extracted and started with `bin\server.bat` using Java 17 or later, with the same environment variables. Configure both phones with the same reachable LAN server IP, not the phone's localhost.
