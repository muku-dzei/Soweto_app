# Local Android Prototype Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver a fully working offline Java/XML Android prototype with local Customer/Vendor accounts, persistent listings and carts, and transactional simulated orders.

**Architecture:** Room is the source of truth for accounts and marketplace state; repositories own asynchronous access and transactions; ViewModels own screen/form state; Activities own lifecycle, navigation, media launchers, and simple binding. SharedPreferences stores only the active account session.

**Tech Stack:** Java 17, Android XML Views, Room, ViewModel/LiveData, Material Components, PBKDF2-HMAC-SHA256, Robolectric/JUnit.

**Spec:** `docs/superpowers/specs/2026-11-02-local-android-prototype-design.md`

## Global Constraints

- Java/XML only; no Kotlin or Compose source.
- One normalized email belongs to exactly one `CUSTOMER` or `SELLER` account.
- No default credentials, admin role, real payment, cloud sync, or Android-to-Node integration.
- Preserve the emblem and approved warm visual standard.
- Use integer minor units for persisted totals and an atomic Room checkout transaction.
- Preserve existing products; seed/system products remain read-only.

## Review Focus

- Wrong-role and mixed-case email login must fail or normalize safely without changing account roles; Task 2.
- Process restart during session restoration must wait for Room rather than exposing a guest or seller screen incorrectly; Task 3.
- Gallery/camera URI loss and listing state recreation must retain or clearly recover the form without corrupt products; Task 4.
- Multi-vendor carts with incompatible fulfilment or changed stock must fail before any partial order/stock/cart write; Task 6.
- One vendor must never view or update another vendor's order items or product listings; Tasks 5 and 7.

---

### Task 1: Schema, migrations, and repository result contract

**Files:**
- Create: `app/src/main/java/com/example/sowetomarketplace/data/local/AccountEntity.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/local/PersistedCartEntity.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/local/OrderItemEntity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/local/DemoOrderEntity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/local/ProductEntity.java`
- Create/modify DAOs under: `app/src/main/java/com/example/sowetomarketplace/data/local/`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/local/AppDatabase.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/repo/RepositoryResult.java`
- Test: `app/src/test/java/com/example/sowetomarketplace/LocalMarketplaceStateTest.java`

**Interfaces:**
- Produces `RepositoryResult<T>` with `success(T)`, `failure(Code, String)`, and codes for duplicate email, invalid credentials, role mismatch, validation, insufficient stock, unavailable item, and database failure.
- Produces DAOs for accounts, persisted cart, orders/items, and owned products.

- [ ] Add migration tests from schema versions 1, 2, and 3 to the new schema, asserting products survive and unmappable legacy customer rows are explicitly cleared.
- [ ] Run the migration tests and verify they fail because the new schema is absent.
- [ ] Add entities/DAOs, UUID identifiers, account ownership, minor-unit totals, per-vendor item status, and explicit Room migrations.
- [ ] Run focused migration tests and the full Android suite.
- [ ] Commit as `feat: add local prototype data model`.

### Task 2: Local account registration and password verification

**Files:**
- Create: `app/src/main/java/com/example/sowetomarketplace/auth/PasswordHasher.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/auth/AccountValidator.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/repo/AccountRepository.java`
- Test: `app/src/test/java/com/example/sowetomarketplace/LocalAccountTest.java`

**Interfaces:**
- `PasswordHasher.Hash create(String password)` and `boolean verify(String password, String saltBase64, String hashBase64)`.
- `AccountRepository.register(role, email, password, displayName, storeName, callback)` and `signIn(role, email, password, callback)` return `RepositoryResult<AccountEntity>`.

- [ ] Add tests for API 24 hashing support, unique salts, successful verification, wrong passwords, constant-time comparison path, email normalization, password length, missing vendor store, duplicate email, and wrong-role login.
- [ ] Run focused tests and verify they fail.
- [ ] Implement PBKDF2-HMAC-SHA256 with random salts and the validators/repository on the database executor.
- [ ] Run focused and full Android tests.
- [ ] Commit as `feat: add secure local prototype accounts`.

### Task 3: Registration, login, and asynchronous session restoration

**Files:**
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/model/UserSession.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/SplashActivity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/login/LoginActivity.java`
- Modify: `app/src/main/res/layout/activity_login.xml`
- Modify: `app/src/main/java/com/example/sowetomarketplace/auth/RoleGuard.java`
- Test: `app/src/test/java/com/example/sowetomarketplace/RoleAccessTest.java`
- Test: `app/src/test/java/com/example/sowetomarketplace/LocalAccountUiTest.java`

**Interfaces:**
- `UserSession.restore(Context, AccountRepository, callback)` completes before splash navigation.
- Login screen toggles sign-in/create-account mode while retaining the role supplied by `RoleContract`.

- [ ] Add screen tests for Customer/Vendor registration, successful/failed login, role mismatch, no role tabs, restored session, deleted-account recovery, and logout.
- [ ] Run tests and verify current open login fails them.
- [ ] Bind the account repository, registration fields, inline errors, progress state, and asynchronous splash restoration.
- [ ] Run focused/full tests and manually check first-run navigation through Robolectric.
- [ ] Commit as `feat: complete local account flow`.

### Task 4: Owned listing lifecycle

**Files:**
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/listing/ListingDraftViewModel.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/listing/ListingValidator.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/listing/NewListingActivity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/repo/MarketRepository.java`
- Modify: `app/src/main/res/layout/activity_new_listing.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/ListingAndGuideTest.java`

**Interfaces:**
- ViewModel supports new/edit IDs and produces a validated `Product` owned by the active seller.
- Repository exposes create, update, pause, publish, stock update, and seller-owned query operations with `RepositoryResult` callbacks.

- [ ] Add tests for ownership, blank/invalid data, no fulfilment, draft/publish/pause/edit/stock behavior, image persistence, recreation, and system-product read-only handling.
- [ ] Run focused tests and verify failures.
- [ ] Implement the form state, validation, app-owned image retention, and repository lifecycle methods.
- [ ] Run focused/full tests.
- [ ] Commit as `feat: complete vendor listing lifecycle`.

### Task 5: Persistent marketplace, favourites, profile, and vendor shelf

**Files:**
- Create/modify: focused ViewModels/adapters under `app/src/main/java/com/example/sowetomarketplace/ui/marketplace/` and `ui/profile/`
- Modify: `app/src/main/java/com/example/sowetomarketplace/MainActivity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/ProfileActivity.java`
- Replace: `app/src/main/res/layout/activity_profile.xml`
- Modify: `app/src/main/res/layout/activity_customer_profile.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/MarketplaceUiTest.java`
- Test: `app/src/test/java/com/example/sowetomarketplace/ProfileAndCheckoutTest.java`

**Interfaces:**
- Customer feed exposes only live/in-stock persisted products.
- Customer state is keyed by account ID; vendor shelf is restricted to active seller ownership.

- [ ] Add tests for search/filter/feed visibility, persisted favourites/address, empty states, seller ownership, status filters, and role-specific navigation.
- [ ] Run focused tests and verify fixture/current-email behavior fails.
- [ ] Implement account-keyed repositories/ViewModels and replace hardcoded shelf rows with persisted RecyclerView data.
- [ ] Run focused/full tests.
- [ ] Commit as `feat: persist role-specific marketplace state`.

### Task 6: Persisted cart and atomic checkout

**Files:**
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/repo/CartRepository.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/repo/CheckoutRepository.java`
- Create/modify: `app/src/main/java/com/example/sowetomarketplace/ui/cart/CheckoutViewModel.java`
- Modify: `CartActivity.java`, `OrderReviewActivity.java`, and their XML layouts
- Test: `app/src/test/java/com/example/sowetomarketplace/CheckoutTransactionTest.java`

**Interfaces:**
- Cart is keyed by customer account ID.
- `CheckoutRepository.placeOrder(CheckoutRequest, callback)` atomically validates stock, creates order/items, decrements stock, and clears cart.

- [ ] Add tests for restart persistence, quantities, minor-unit totals, common fulfilment methods, incompatible carts, changed stock, rollback, idempotent tap, order creation, and cart clearing only on success.
- [ ] Run focused tests and verify failures.
- [ ] Implement persisted cart, CheckoutViewModel state, transaction, and explicit simulated-payment UI.
- [ ] Run focused/full tests.
- [ ] Commit as `feat: add transactional local checkout`.

### Task 7: Customer and vendor order tracking

**Files:**
- Create: order ViewModels/adapters/activities and row layouts under `ui/orders/`
- Modify: customer/vendor profile navigation
- Modify: order DAOs/repository as required
- Test: `app/src/test/java/com/example/sowetomarketplace/OrderTrackingTest.java`

**Interfaces:**
- Customer queries combined owned orders.
- Vendor queries only owned order items and may transition `PLACED -> ACCEPTED -> READY -> COMPLETED`.

- [ ] Add tests for customer history, vendor filtering, cross-vendor isolation, legal/illegal status transitions, and empty states.
- [ ] Run focused tests and verify failures.
- [ ] Implement role-specific order screens and guarded status actions.
- [ ] Run focused/full tests.
- [ ] Commit as `feat: add local order tracking`.

### Task 8: Prototype cleanup, documentation, and final evidence

**Files:**
- Remove superseded listing/checkout/admin code and unused dependencies/resources after reference checks.
- Modify: `README.md`
- Create: `docs/TECHNICAL_REPORT.md`
- Create: final `docs/images/*.jpg`

**Interfaces:**
- Produces a debug APK and repeatable assessor demo beginning with user-created accounts.

- [ ] Run searches for retired flows, plain-text/default credentials, unused admin role, duplicate image libraries, Kotlin/Compose, placeholder actions, and misleading production claims.
- [ ] Remove only verified dead code/dependencies and centralize remaining visible strings.
- [ ] Update README/report with registration-first demo steps, architecture, local-security limits, test levels, and Node separation.
- [ ] Run Android tests/build/lint, Room migrations, Node tests/audit, and `git diff --check`.
- [ ] Request whole-branch review; fix all Critical/Important findings with focused tests.
- [ ] Regenerate implemented screenshots, APK, and downloadable archive.
- [ ] Commit final fixes as `fix: complete working Android prototype`.

