# Corrected proposal: implementation and review record

This document maps the current Java/XML Android app and Java shared server to the corrected *Market Connect Soweto* presentation. The functional requirements appear on **physical slide 14, printed slide 13**. “Trader”, “Vendor” and the internal `SELLER` role refer to the same actor.

The existing emblem, colour values and themes are preserved. Local demo and connected operation are both explicit choices. The Java server is supplied for operation on a reachable computer; this delivery does not publish a public service or transfer real money.

## FR1–FR8 traceability

| ID and corrected requirement | Implemented screen and behavior | Main source / evidence | Boundary |
|---|---|---|---|
| **FR1 AUTHENTICATION** — Register/login; role-based customer, trader and admin access. | Role selection routes to the chosen role's registration/sign-in. Administrator screen is guarded. Local first-admin setup is available only when no local admin exists; shared admin bootstrap uses operator environment variables. | `RoleSelectionActivity`, `LoginActivity`, `AccountRepository`, `UserSession`, `RoleGuard`, `AdminRepository`; server `/auth/*`. `LocalAccountTest`, `RoleAccessTest`, `AdminReviewDomainTest`. | No default admin password, public admin registration, password recovery or social login. Local and shared accounts are separate. |
| **FR2 LISTINGS** — Trader creates, edits, removes and categorises products. | Vendor shelf exposes create, edit, resume draft, stock adjustment and confirmed deletion. Editor retains the saved product ID/photo/metadata, offers category override and price units, and stores location/hours/fulfilment. | `ProfileActivity`, `NewListingActivity`, `ListingDraftViewModel`, `ListingValidator`, `MarketRepository`; server `/products` and `/images`. `ListingCompletionTest`, server ownership tests. | Only owned listings can change. Seed demonstration listings are read-only. Shared images must be uploaded; device-only photo URIs are not shared as links. |
| **FR3 SEARCH** — Keyword, category, price and availability filters. | Marketplace home provides keyword/category browsing; Market Guide adds price/total-budget constraints, unit and requested quantity. Customer results require active status and positive, sufficient stock. | `MainActivity`, `MarketRepository`, `MarketGuideActivity`, `MarketInsightsEngine`. `FeatureIntegrationTest`, `MarketInsightsEngineTest`. | Availability is an enforced published/in-stock filter. Draft/paused stock is managed on the owner's shelf, not returned as a customer offer. |
| **FR4 AI SEARCH** — Natural-language query translated into marketplace filters. | English requests such as “10 kg rice under 300 ZMW” are parsed into product/category/unit/quantity/budget filters, with clarification for missing units or unsupported language. | `MarketConnectAiService.LocalSearchParser`, `MarketGuideRules`, `MarketInsightsRepository.request`. `SearchParserGroundingTest`, `MarketGuideRulesTest`. | Deterministic rules, not a live LLM. Language/phrase coverage is bounded; no multilingual translation or automatic conversion between selling units. |
| **FR5 PRICE INSIGHT** — Compare available seller prices and explain differences. | Guide cards show actual seller unit prices, requested totals, stock and revision dates. Comparable groups show a recent listed range only when samples are sufficient. | `MarketGuideActivity`, `MarketInsightsEngine.compare`, `MarketInsightsRepository`. `MarketInsightsEngineTest`. | Explanations are limited to recorded price/unit/quantity/availability facts. The app cannot establish quality differences or a seller's private reasons for charging more. Stale/unknown records are labelled. |
| **FR6 ORDERING** — Cart, order confirmation, simulated mobile-money payment and tracking. | Account-scoped cart supports quantity/removal. Review recalculates pickup/delivery fees, stores a simulated cash/mobile-money selection, confirms the order and shows per-item customer progress. Vendors fulfil only their own items. | `CartRepository`, `CartActivity`, `OrderReviewActivity`, `CheckoutViewModel`, `CheckoutRepository`, `OrderRepository`, `OrderHistoryActivity`; server `/orders` and `/order-items/*/status`. `CartAccountRegressionTest`, `PickupReviewTotalTest`, `CheckoutTransactionTest`, `OrderTrackingTest`, HTTP stock-race/idempotency tests. | No payment gateway or real charge. Delivery is a fixed ZMW 25; pickup is zero. Updates refresh through the service rather than push notifications. |
| **FR7 TRADER AI** — Sales summaries, stock alerts and demand insights. | Vendor dashboard/shelf shows real stock states; Trader insights shows completed sales value, contributing items, top products and eligible demand/stock-cover estimates. | `MarketInsightsActivity`, `MarketInsightsRepository`, `MarketInsightsEngine`; owned `order_items` and order snapshots. `MarketInsightsRepositoryTest`, `MarketInsightsEngineTest`. | Rule-based arithmetic. Demand needs three distinct UTC order dates within the last seven days; each product must qualify separately. No fabricated data, trained forecast, measured accuracy or push stock alerts. |
| **FR8 ADMINISTRATION** — Seller verification, category management and monitoring. | Guarded Administrator dashboard toggles verification, adds/removes categories and shows recorded actions/account counts. Product details show actual public verification information. | `AdminActivity`, `AdminRepository`, `CategoryDao`, `ActivityEventDao`, `VendorProfileRepository`; server `/admin/*` and `/vendors/*`. `AdminReviewDomainTest`, connected/HTTP permission tests. | Verification records the administrator's decision. It does not claim an independent quality audit or prevent unverified traders from publishing. There is no separate complaint/report-handling workflow. |

Additional customer journey: a customer can submit a 1–5 rating/comment from a **completed** purchased item in **My orders**. Reviews carry the product and vendor IDs, are unique per customer/product, and appear on product details with an average calculated from actual review rows. This is a completed-purchase, seller-linked product review; there is no independent unsolicited seller-rating form or separate seller-wide rating dashboard. Relevant code: `ReviewRepository`, `ReviewEntity`, `ReviewDao`, `OrderHistoryActivity` and `ProductDetailActivity`. Relevant tests: `AdminReviewDomainTest`, `ProductDetailTest`, `OrderTrackingTest` and server review tests.

## What the advisory features actually calculate

The Guide compares offered prices, not a market-wide fair value. A group matches normalized product title, category, currency and selling unit. A bag is not converted into kg, and two offers do not prove identical package contents or quality. A range needs at least **two matching offers updated within seven days**. Stale and unknown-date offers can still be displayed with labels but do not support the recent range. A total-budget constraint applies to `unit price × requested quantity`; a separately expressed per-unit cap can also apply.

Insights count only currently completed vendor order items whose **parent order creation timestamps** lie in the rolling seven-day window. Revenue sums the purchased unit-price snapshots times quantity, excluding delivery fees; it is sales value, not profit. Dates are grouped in UTC. The observed period runs from the earliest included order date through today, including zero-sale dates. A projection needs at least three distinct dates, both for the store summary and independently for each product.

```text
average daily listing units = completed listing units / observed days
next seven days estimate   = average daily listing units × 7
product stock cover        = current product stock / eligible product daily average
```

The UI reports insufficient history when these conditions are not met. Store totals count listing units and may combine different selling units; they are not a kg/litre conversion. There is no seasonality model, prior-period growth calculation, automatic slow-moving-product classification or measured prediction-accuracy percentage. Low-stock status identifies published quantities of two or fewer; reminders are in-app information, not push alerts.

The proposal's multilingual readiness remains future work as data and language support mature. Current help/search is English, with an explicit unsupported-language message. No external language-model credential or live LLM endpoint is required.

## Review walkthrough

### Local demo on one device

1. Start the app and use **Choose local or shared market → Use local demo**.
2. Choose Vendor, create a vendor account and store, then create a listing with a title, description, category, price/unit, stock, location and fulfilment method. Save it as a draft.
3. Open **My Store → Drafts → Resume draft**. Confirm the fields/photo/unit remain, then publish. Use Edit and Adjust stock; use a disposable listing to demonstrate Delete confirmation.
4. Sign out and create a Customer account on the same device. Search the listing and open its full product details. Try Market Guide with a product/unit/budget query and inspect available-offer evidence.
5. Add to cart, change quantity, and review the order. Switch pickup/delivery to demonstrate the fee changing from zero to ZMW 25. Choose a simulated payment method and place the order.
6. Switch to the vendor's account, open Customer orders and advance the purchased item through Accepted, Ready and Completed. Switch back to the customer and open My orders to see per-item progress and leave a review.
7. Open Market administrator. If this local database has none, choose your own first administrator credentials. Verify the vendor and add/remove a category; inspect the activity record.
8. Open Trader insights as the vendor. Fresh demonstrations normally show **insufficient history**; completing several purchases today does not satisfy three distinct-day history.

The local sample catalog may contain demonstration sellers without login accounts. Use the listing created by your own vendor for the fulfilment/review walkthrough.

### Two devices with the shared Java server

1. Build and start the server using [server/README.md](../server/README.md). Retain a stable SQLite database path. For administrator testing, set `MARKET_ADMIN_EMAIL` and `MARKET_ADMIN_PASSWORD` before startup; no default credentials exist.
2. Put the server computer and both devices on a reachable LAN. Allow the server's configured port through the computer's firewall. Check `/health` from the server computer.
3. On both phones choose the same origin in **Choose local or shared market**, such as `http://192.168.1.10:8080`. An emulator on that computer uses `http://10.0.2.2:8080`.
4. Register a Trader on device A and a Customer on device B. Publish a new listing on A, including a JPEG/PNG/WebP photo of at most 2 MiB. Refresh B's market and confirm the product/photo appears there.
5. Purchase on B, fulfil on A and refresh B's My orders. Complete the item, submit a review on B and refresh its product details. Sign in as the configured administrator to demonstrate shared verification/categories.
6. Restart the server using the same database file. Sign in/refresh and confirm persisted accounts, products, order history and reviews remain.

Changing market signs out and switches to a separate local database/cache. Records are not imported between local mode and a shared server. Favourites, saved delivery address and working cart remain device-local, even in shared mode. No public hosting or deployment is performed by these steps.

## Verification record

Run from the repository root with Gradle JDK 25, Android SDK Platform 34 and the declared dependencies available:

```bash
bash ./gradlew :app:testDebugUnitTest :server:test :app:assembleDebug :app:lintDebug
bash ./gradlew :server:installDist
```

On Windows, substitute `gradlew.bat`. Source/bytecode compatibility remains Java 17. Reports are generated under `app/build/reports/` and `server/build/reports/`; the Gradle daemon's JDK version is a build requirement, not the Android runtime language level.

Verification recorded on 8 November 2026. See [machine-readable evidence](artifacts/proposal-completion-verification.json) and [artifact checksums](artifacts/proposal-completion-checksums.sha256).

| Final check | Recorded result |
|---|---|
| Android JVM suite (`:app:testDebugUnitTest`) | **110 tests passed; 0 failures/errors/skips** |
| Java HTTP/server suite (`:server:test`) | **18 tests passed; 0 failures/errors/skips** |
| Debug APK (`:app:assembleDebug`) | **Passed** |
| Android lint (`:app:lintDebug`) | **Completed; 0 errors, 384 warnings remain** |
| Java distribution (`:server:installDist`) | **Passed** |
| Emblem/colour/theme byte comparison with pre-change baseline | **All 4 files byte-identical to baseline** |
| APK/screenshot artifact checksums | **Recorded in the checksum file linked above** |
| Actual Android API 24 runtime | **Local journey: 27 checkpoints; connected journey: 33 checkpoints passed** |
| Actual Java server runtime | **25 checks over 58 HTTP requests passed, including restart persistence** |

See the [runtime validation record](RUNTIME_VALIDATION.md) for the Android 7 password-provider defect found during emulator execution, its compatible Java fix, actual screenshots, reproduction commands and remaining test limits. The tested APK is version **1.1.2-prototype**, versionCode **4**.

Meaningful regression coverage includes same-ID draft resume and retained metadata, cross-owner rejection, cart account changes/late loads, pickup totals, checkout rollback, customer-visible item status/aggregate, review eligibility, administrator guards, category/verification actions, unit-aware comparisons, insufficient-history projections, two-client stock races, persistent restarts and safe checkout retries. Tests do not establish usability, network reachability on every LAN or forecast accuracy.

## Delivery files and historical material

- [Current proposal-completion APK](artifacts/soweto-marketplace-proposal-complete-debug.apk)
- [Earlier layout-render archive (demo fixtures)](artifacts/soweto-marketplace-proposal-complete-screens.zip)
- [Actual Android emulator screenshots and evidence ZIP](artifacts/soweto-marketplace-device-checks.zip)
- [Prebuilt Java shared server ZIP](artifacts/soweto-java-shared-server.zip)
- [Architecture and technical explanation](TECHNICAL_REPORT.md)
- [Build and connection instructions](../README.md)
- [Java server API/run guide](../server/README.md)

The current screen archive contains 12 native renders of implemented layouts using explicit demo fixtures; these are not live-market or emulator/device screenshots.

The older prototype APKs, design boards, integration notes and `marketplace-server/` Node service remain in the repository as history. They do not describe the current connected Java runtime. The current app/server contain Java source; XML defines Android views and Gradle Kotlin DSL defines build configuration.

Remaining scope: real payments, password recovery, push notifications, multilingual processing, in-app messaging, complaint handling, delivery routing, public HTTPS hosting, production operations and app-store release are not implemented. Administrator access and rules-based guidance are implemented within the specific boundaries above; they should not be presented as a production identity provider or a validated AI prediction service.
