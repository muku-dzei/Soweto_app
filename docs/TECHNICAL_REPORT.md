# Soweto Marketplace: implementation report

## Purpose and scope

Soweto Marketplace implements the customer, trader and administrator journeys in the corrected *Market Connect Soweto* presentation. It combines a Java/XML Android application with a persistent Java server, so a product published on one device can be purchased on another device connected to the same market. The original emblem, colour resources and theme files are retained.

A separate local demo runs without the server. It is useful for showing the interface and storage on one device; it cannot share records with another phone. Payments are simulated in both modes. The [requirements matrix](PROPOSAL_IMPLEMENTATION.md) maps FR1–FR8 to the actual screens, classes and limits.

## Actors and use cases

“Trader” in the proposal corresponds to the app's Vendor/Seller role. An account has one role; changing screens does not grant another role.

```mermaid
flowchart LR
    C[Customer] --> A[Register or sign in]
    T[Trader / Vendor] --> A
    D[Administrator] --> L[Administrator sign in]
    C --> S[Search and compare active offers]
    C --> P[Read product and seller details]
    C --> O[Review cart and place simulated order]
    C --> H[Track own items and review completed purchase]
    T --> M[Create, resume, edit and delete owned listings]
    T --> I[Adjust stock and fulfil own order items]
    T --> F[Read recorded sales and demand estimate]
    D --> V[Manage seller verification]
    D --> K[Manage categories]
    D --> E[Monitor activity records]
```

Customers and Traders self-register. The first local administrator is set up explicitly from the Administrator entry when the local database has none. A shared-market administrator is bootstrapped only from the server operator's environment variables. Neither the APK nor the server supplies a default administrator password.

## Architecture

The interface asks repositories for operations and observable data. Repositories select either Room operations for local mode or HTTP operations for shared mode. This keeps networking out of individual button handlers and lets the same screen present local records or server responses.

```mermaid
flowchart TB
    subgraph Phone[Android device — Java 17 / XML]
      UI[Activities and XML views]
      REPO[Account, market, cart, checkout,
      order, review and admin repositories]
      RULES[English parser and deterministic
      comparison / insight rules]
      ROOM[(Room v5: local records
      or separate shared-market cache)]
      SETTINGS[UserSession and RemoteConfig]
      UI --> REPO
      UI --> RULES
      REPO --> ROOM
      RULES --> ROOM
      REPO --> SETTINGS
    end
    REPO -->|Shared mode: JSON / bearer session| API
    subgraph Computer[User-operated Java server]
      API[MarketplaceServer — JDK HttpServer]
      STORE[MarketplaceStore — validation,
      authorization and transactions]
      SQLITE[(Persistent SQLite database)]
      API --> STORE --> SQLITE
    end
    Other[Second Android device] -->|Same configured server| API
```

`RemoteConfig` stores the chosen origin and token. Changing markets signs the user out and closes the previous database after pending writes. The local demo and each server origin use different database names. `RemoteSync` updates the shared-mode Room cache from server responses; a failed connected mutation returns an error instead of falling back to local success. Refresh is request-based, not a background push subscription.

Favourites, saved address and working cart are device-local, scoped to the signed-in account. The server owns shared accounts, inventory, images, orders, reviews, categories and administration records. A shared-mode Room account row is a sanitized cache; server password hashes are not sent to Android.

## Main implementation classes

| Responsibility | Classes and role |
|---|---|
| Entry and identity | `SplashActivity`, `RoleSelectionActivity`, `LoginActivity`, `UserSession`, `AccountRepository`, `PasswordHasher`, `RoleGuard` |
| Connection | `ConnectionSettingsActivity`, `RemoteConfig`, `RemoteApi`, `RemoteSync` |
| Catalog and ownership | `MainActivity`, `ProfileActivity`, `MarketRepository`, `ProductEntity`, `ProductDao` |
| Listing editor | `NewListingActivity`, `ListingDraftViewModel`, `ListingValidator`; same product ID on resume/edit |
| Product and seller | `ProductDetailActivity`, `VendorProfileRepository`, `ReviewRepository`; public identity excludes seller email |
| Cart and checkout | `CartRepository`, `CartActivity`, `OrderReviewActivity`, `CheckoutViewModel`, `CheckoutRepository` |
| Tracking | `OrderHistoryActivity`, `OrderRepository`, `DemoOrderEntity`, `OrderItemEntity`, `OrderDao` |
| Guidance and insights | `MarketGuideActivity`, `MarketGuideRules`, `MarketConnectAiService.LocalSearchParser`, `MarketInsightsRepository`, `MarketInsightsEngine`, `MarketInsightsActivity` |
| Administration | `AdminActivity`, `AdminRepository`, account/category/activity DAOs |
| Java service | `ServerMain`, `MarketplaceServer`, `MarketplaceStore`, `PasswordService`, `ApiException` |

Java 17 is the application/server source target; Android uses XML Views. Build scripts use Gradle Kotlin DSL, but application and server source are Java. Gradle 9.6 itself selects JDK 25 through the daemon criteria file. Android compiles/targets SDK 34 with minimum SDK 24. The generated server distribution runs on Java 17 or later and does not require an Android SDK at runtime.

## Persistence and data relationships

Room v5 adds managed categories, activity events, reviews, account verification and a product selling unit to the existing account/listing/cart/order schema. Migrations preserve owned records rather than resetting the database. Older migration tests exercise supported upgrade paths.

| Data | Why it is stored |
|---|---|
| Account | Stable ID, role, display/store names, verification and local password metadata |
| Product | Owner ID, editable description/category, price/unit, image, stock, draft/status, location and hours |
| Cart item | Account/product key and quantity; isolates each customer's working cart |
| Order header | Customer, fulfilment/address/notes, simulated payment choice, integer-money totals and creation time |
| Order item | Product/vendor IDs, purchase-time title/price/quantity and vendor progress |
| Review | Completed order-item reference, reviewer/product/vendor IDs, rating, comment and date |
| Category / activity event | Administrator-managed taxonomy and recorded actions |

The server additionally stores session-token digests, shared image bytes and checkout idempotency keys. Server prices and order totals use integer ngwee: ZMW 25.50 is 2,550 minor units. This avoids accumulating binary floating-point rounding errors in money calculations. Order-item snapshots retain the purchased title and price when a listing is later edited or removed.

## Order transaction and tracking

The cart is a proposed purchase. The authoritative checkout re-reads each product and verifies current stock, price, publication status and fulfilment support. Delivery costs ZMW 25; pickup costs zero. Delivery requires an address. The app updates the review total when the fulfilment method changes.

```mermaid
sequenceDiagram
    actor Customer
    participant App as Android checkout
    participant API as Java API / local repository
    participant DB as SQLite / Room transaction
    Customer->>App: Confirm items, fulfilment and simulated payment
    App->>API: Submit product IDs, quantities and request ID
    API->>DB: Begin transaction
    API->>DB: Read current products; validate stock and fulfilment
    alt Every item is valid
        API->>DB: Write order and immutable item snapshots
        API->>DB: Deduct stock; update listing availability
        API->>DB: Commit
        API-->>App: Order reference and authoritative totals
        App->>App: Clear purchased cart after success
        App-->>Customer: Order confirmation; no payment taken
    else An item is invalid
        API->>DB: Roll back
        API-->>App: Explicit validation / stock error
        App-->>Customer: Keep cart for correction
    end
```

In local mode these changes, including clearing the persisted cart, occur in one Room transaction. In shared mode the server uses a SQLite transaction and conditional stock updates. Two customers cannot both buy the same final unit. A stable checkout request key lets the server return the original result after an ambiguous retry rather than creating a duplicate order.

A Trader can advance only an owned item through `PLACED → ACCEPTED → READY → COMPLETED`. The order header reflects the least advanced child item. For example, an order with one Ready item and one Accepted item remains Accepted overall; the customer can still see each item's individual progress. Reviews require the purchasing customer's completed item and allow one review per customer/product. The product screen derives its displayed average from stored reviews and shows no invented default rating.

## Guidance and demand calculations

The “AI” requirements are implemented as inspectable rules over marketplace data. No live LLM, external model key, or generative claim about seller quality is needed.

The English parser extracts supported product words, category, quantity, unit and price constraints. The Market Guide applies an optional category override and total budget. Offers must be published, have positive stock and support the requested quantity. Comparisons use a matching normalized title, category, currency and selling unit; kilograms are not treated as bags. Cards show unit price, requested total, available quantity and revision date. A price range needs at least two matching offers updated within seven days; stale or unknown dates are labelled and insufficient samples do not produce a range. The listed facts do not establish product quality or explain a seller's private costs.

Trader summaries include completed order items whose order creation time falls in the preceding seven days. They show revenue, listing-unit counts, contributing item counts and distinct UTC order dates. A demand estimate requires sales on at least three distinct dates within that window. The daily average divides completed units by the inclusive span from the earliest contributing order date to today, including dates without sales; the next-seven-day estimate multiplies that average by seven. Product stock cover divides current stock by that product's eligible average demand. With too little history, the UI shows an insufficient-history message. Combined store “listing units” are not a physical conversion between kg, bags and pieces.

These calculations are descriptive and arithmetic. They have no trained forecast model or measured prediction accuracy, and order dates are not delivery-completion timestamps. English help explains checkout, payment, collection, privacy and administrator/contact arrangements. Requests for other languages produce a support limitation instead of pretending to translate.

## Access and failure handling

Local passwords use salted PBKDF2 hashing. Shared login uses the server's password verifier and role-bound bearer sessions; server-side ownership comes from the authenticated account, not a caller-supplied owner ID. Public account responses omit salts and hashes. Vendor public profiles omit private email.

Cart binding clears stale account memory and rejects late results from a previous account. The server also checks ownership and stock independently of Android controls. Connected errors remain visible and do not create an alternate local purchase. Local-network HTTP is accepted by the debug connection flow; a public deployment would require HTTPS termination and operational setup beyond this repository's LAN demonstration.

## Verification and academic demonstration

The executable checks are:

```bash
bash ./gradlew :app:testDebugUnitTest :server:test :app:assembleDebug :app:lintDebug
```

Android tests use Robolectric and Room; server tests make HTTP requests against temporary persistent SQLite databases. The suites cover account/role restrictions, schema migration, owned draft resume, account-isolated carts, stock/total calculations, rollback, status aggregation, completed-purchase reviews, admin permissions, meaningful comparison/forecast limits, concurrent checkout and restart persistence. Final counts and outcomes are recorded in [the implementation verification record](PROPOSAL_IMPLEMENTATION.md#verification-record); this report does not substitute source inspection for a passing test run.

The [debug APK](artifacts/soweto-marketplace-proposal-complete-debug.apk) and [screenshots](artifacts/soweto-marketplace-proposal-complete-screens.zip) demonstrate the current implementation. Earlier design boards and local-prototype artifacts remain historical material. The separate `marketplace-server/` Node experiment is also historical; the current Android connection uses the Java `server/` module.

## Remaining limits

This is an academic application service operated on a reachable computer, with no public hosting included. Real payment processing, password recovery, push notifications, multilingual processing, in-app chat and delivery routing are outside the implemented scope. Favourites, addresses and carts do not synchronize across devices. Shared image uploads are limited to 2 MiB and supported raster formats. The app is a debug build under the existing example package name. A demonstrated rule-based estimate is not evidence of forecast accuracy, and administrator verification records an operator's decision rather than independently proving product quality.
