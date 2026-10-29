# Role-Aware Marketplace Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the Java/XML Android interface around the approved six-screen design, enforce customer/vendor boundaries, and add functional local marketplace state without changing the secured server contract.

**Architecture:** Keep the existing activities, repositories, Room database, and Market Connect assistance service. Centralize role parsing and destination authorization, add focused Room entities/DAOs for the new local state, use a dedicated staged listing activity and order-review activity, and make the existing profile destination render a role-specific layout.

**Tech Stack:** Java 17, Android XML, Material Components, Room, LiveData, Coil, Robolectric/JUnit, Node test runner for the unchanged marketplace server.

**Spec:** `docs/superpowers/specs/2026-10-29-role-aware-marketplace-redesign.md`

## Global Constraints

- Preserve `@drawable/ic_soweto_emblem` as launcher, splash/loadout, login, and compact in-app logo.
- Write all Android production and test code in Java with Android XML resources; do not introduce Kotlin or Jetpack Compose.
- Keep the existing forest `#183A2C`, terracotta `#C85A3D`, sand, ivory, charcoal, and muted-olive palette.
- Customer sessions cannot see or open seller shelf, inventory, Sell, listing, or publish controls.
- Login represents exactly one preselected customer or vendor role and never contains a role toggle.
- Rename visible AI terminology to Market Guide, Suggested category, and Price guidance while retaining the current service layer.
- Checkout and locally persisted orders remain explicitly demo/simulated.
- Do not change marketplace-server API contracts in this release.
- Use TDD for every behavior change and run the complete Android and server suites before completion.

## Review Focus

- Missing, malformed, or administrator role extras return to role selection without creating a session.
- Session role changes while a seller destination is open immediately deny customer access.
- Room migration preserves existing products while adding local listing/profile/order tables.
- Activity recreation preserves listing progress, cart notes, delivery selection, and order review state.
- Logout clears persisted role and task history so Back cannot reopen seller screens.

---

### Task 1: Typed role flow and seller destination guards

**Files:**
- Create: `app/src/main/java/com/example/sowetomarketplace/auth/RoleContract.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/auth/RoleGuard.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/RoleSelectionActivity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/login/LoginActivity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/model/UserSession.java`
- Delete: `app/src/main/java/com/example/sowetomarketplace/LoginActivity.java`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/res/layout/activity_role_selection.xml`
- Modify: `app/src/main/res/layout/activity_login.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/RoleAccessTest.java`

**Interfaces:**
- Produces: `RoleContract.putRole(Intent, UserRole)`, `RoleContract.readRole(Intent)`, and `RoleGuard.requireSeller(Activity)`.
- Consumes: `UserSession.UserRole`, `UserSession.loginAsCustomer`, `loginAsSeller`, and `logout`.

- [ ] **Step 1: Write failing role-flow tests** proving customer/vendor buttons explicitly open `ui.login.LoginActivity`, each login shows only its role fields and copy, unsupported/missing roles return to role selection, and no role-toggle IDs exist.
- [ ] **Step 2: Run `:app:testDebugUnitTest --tests '*RoleAccessTest'` and verify failures are caused by the current ambiguous activity, toggle UI, and default-customer behavior.**
- [ ] **Step 3: Add `RoleContract`, simplify role selection, remove the duplicate root login activity/manifest entry, and rebuild role-selection/login XML around the emblem and approved cards.**
- [ ] **Step 4: Write failing authorization tests** proving customer access to seller actions is rejected and logout clears role/back-stack intent state.
- [ ] **Step 5: Implement `RoleGuard`, persisted session role restoration/clearing, and seller checks at every seller entry point.**
- [ ] **Step 6: Run the targeted tests and full Android suite; commit `feat: separate customer and vendor access`.**

### Task 2: Persist local listing, customer, and demo-order state

**Files:**
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/local/AppDatabase.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/local/ProductEntity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/local/ProductDao.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/repo/MarketRepository.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/local/FavoriteEntity.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/local/AddressEntity.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/local/DemoOrderEntity.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/local/CustomerDao.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/local/OrderDao.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/repo/CustomerRepository.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/data/repo/DemoOrderRepository.java`
- Test: `app/src/test/java/com/example/sowetomarketplace/LocalMarketplaceStateTest.java`

**Interfaces:**
- Produces: listing fields `stockQuantity`, `listingStatus`, `pickupEnabled`, `deliveryEnabled`, `isDraft`; LiveData for shelf filters/favourites/addresses/orders; `DemoOrderRepository.placeDemoOrder(OrderDraft)`.
- Consumes: existing product mapping and `CartRepository` snapshots.

- [ ] **Step 1: Write failing DAO/repository tests** for draft persistence, stock/status filters, favourite toggling, address replacement, seller notes, delivery selection, and demo-order history.
- [ ] **Step 2: Add a migration test fixture with the current database version and verify the new migration test fails before schema changes.**
- [ ] **Step 3: Implement the focused entities/DAOs, extend product mapping, bump the Room version, and add an explicit migration that preserves existing products with safe defaults.**
- [ ] **Step 4: Implement repositories without exposing mutable entity lists and run targeted persistence tests.**
- [ ] **Step 5: Run the full Android suite; commit `feat: persist local marketplace account state`.**

### Task 3: App-wide design system and marketplace feed

**Files:**
- Modify: `app/src/main/res/values/colors.xml`
- Modify: `app/src/main/res/values/themes.xml`
- Modify: `app/src/main/res/values-night/themes.xml`
- Modify: `app/src/main/res/values/dimens.xml`
- Create: `app/src/main/res/drawable/` focused card, chip, field, status, and placeholder resources
- Modify: `app/src/main/res/layout/activity_splash.xml`
- Modify: `app/src/main/res/layout/activity_main.xml`
- Modify: `app/src/main/res/layout/item_product_card.xml`
- Modify: `app/src/main/java/com/example/sowetomarketplace/MainActivity.java`
- Modify: `app/src/main/res/menu/bottom_nav_menu.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/MarketplaceUiTest.java`

**Interfaces:**
- Produces: role-specific bottom navigation and a two-column marketplace adapter with compact add/favourite actions.
- Consumes: `CustomerRepository.toggleFavorite`, `CartRepository.addToCart`, existing product feed/search/category sources.

- [ ] **Step 1: Write failing UI tests** for the emblem, customer versus vendor menu items, Market Guide title, two-column grid, product metadata, favourite, and cart actions.
- [ ] **Step 2: Run targeted tests and confirm failures match the old linear feed and shared menu.**
- [ ] **Step 3: Consolidate colour/dimension/style resources and rebuild splash/main/product layouts to the approved photography-led design.**
- [ ] **Step 4: Implement role-specific menu inflation and grid behavior; keep category/search state and offline image placeholders.**
- [ ] **Step 5: Test long names, empty feed, offline images, and font scaling; run the full suite and commit `feat: apply marketplace visual standard`.**

### Task 4: Market Guide and guided vendor listing

**Files:**
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/listing/NewListingActivity.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/listing/ListingDraftViewModel.java`
- Create: `app/src/main/res/layout/activity_new_listing.xml`
- Create: `app/src/main/res/layout/view_listing_photos.xml`
- Create: `app/src/main/res/layout/view_listing_details.xml`
- Create: `app/src/main/res/layout/view_listing_price.xml`
- Create: `app/src/main/res/layout/view_listing_review.xml`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/example/sowetomarketplace/MainActivity.java`
- Modify: `app/src/main/res/layout/bottom_sheet_ask_ai.xml`
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/ai/MarketConnectAiService.java`
- Retire after migration: `app/src/main/res/layout/bottom_sheet_sell.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/ListingAndGuideTest.java`

**Interfaces:**
- Produces: vendor-only staged listing activity with saved draft state and Market Guide bottom sheet.
- Consumes: `RoleGuard.requireSeller`, Market Connect categorisation/price/search services, camera/gallery URI handling, and `MarketRepository` draft/publish operations.

- [ ] **Step 1: Write failing tests** for seller-only entry, four listing stages, restoration, editable suggestions, photo actions, stock/fulfilment validation, save draft, and publish.
- [ ] **Step 2: Write failing copy tests** ensuring visible `Ask AI`, `AI Pick`, `AI Category`, and `AI Price Advisor` strings are absent from resources/screens.
- [ ] **Step 3: Implement the staged activity/ViewModel and migrate existing camera/gallery and recommendation behavior.**
- [ ] **Step 4: Restyle/rename the assistance sheet to Market Guide with interpreted request, results, empty, and error states.**
- [ ] **Step 5: Run targeted and full tests; commit `feat: add guided local listing and market guide`.**

### Task 5: Role-aware customer profile and vendor shelf

**Files:**
- Modify: `app/src/main/java/com/example/sowetomarketplace/ProfileActivity.java`
- Create: `app/src/main/res/layout/activity_customer_profile.xml`
- Replace contents: `app/src/main/res/layout/activity_profile.xml` as the vendor shelf
- Create: `app/src/main/res/layout/item_shelf_product.xml`
- Create: `app/src/main/res/layout/item_favourite_product.xml`
- Create: `app/src/main/res/layout/item_demo_order.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/ProfileAndShelfTest.java`

**Interfaces:**
- Produces: customer account UI and functional vendor shelf filters/actions from one role-aware destination.
- Consumes: `CustomerRepository`, `DemoOrderRepository`, `MarketRepository`, `RoleGuard`, and `NewListingActivity`.

- [ ] **Step 1: Write failing tests** proving customers receive profile/orders/favourites/addresses and never shelf controls, while vendors receive shelf metrics/filters/actions and never customer data.
- [ ] **Step 2: Write failing tests** for functional Live/Drafts/Low stock/Paused filtering, pause/resume, edit, duplicate, and add-listing actions.
- [ ] **Step 3: Implement role-specific layout inflation and adapters, with sample-labelled aggregate metrics only.**
- [ ] **Step 4: Add emblem logout confirmation; clear session/task on logout; verify direct seller intents are denied after role changes.**
- [ ] **Step 5: Run targeted and full tests; commit `feat: separate customer profile and vendor shelf`.**

### Task 6: Cart, order review, and demo history

**Files:**
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/cart/CartActivity.java`
- Modify: `app/src/main/res/layout/activity_cart.xml`
- Modify: `app/src/main/res/layout/item_cart_product.xml`
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/cart/OrderReviewActivity.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/cart/OrderDraftViewModel.java`
- Create: `app/src/main/res/layout/activity_order_review.xml`
- Create: `app/src/main/res/layout/item_order_review_product.xml`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/CheckoutFlowTest.java`

**Interfaces:**
- Produces: grouped cart UI and `OrderReviewActivity` with persisted demo order placement.
- Consumes: immutable `CartRepository` snapshots, customer address state, and `DemoOrderRepository.placeDemoOrder`.

- [ ] **Step 1: Write failing tests** for seller grouping, delivery/pickup totals, note/state restoration, cart-to-review navigation, Back restoration, demo labelling, order placement, history, and cart clearing only after placement.
- [ ] **Step 2: Rebuild cart layout/adapter around seller groups and create the order-draft ViewModel.**
- [ ] **Step 3: Implement order-review layout/activity with address, notes, payment choice, totals, and explicit demo confirmation.**
- [ ] **Step 4: Persist placed demo orders and expose them in customer history.**
- [ ] **Step 5: Run targeted and full tests; commit `feat: add reviewable demo checkout flow`.**

### Task 7: Accessibility, regression verification, and implemented screenshots

**Files:**
- Modify: affected Java/XML files from Tasks 1–6 only where verification identifies defects
- Create outside repository: `/workspace/role-aware-redesign-pictures/`

**Interfaces:**
- Consumes: the completed app and all prior test interfaces.
- Produces: verified APK and rendered screens for splash, role selection, each login, customer marketplace, Market Guide, listing stages, vendor shelf, customer profile, cart, and order review.

- [ ] **Step 1: Add or refine tests for 48dp targets, content descriptions, long text, empty states, and seller-access denial after recreation/logout.**
- [ ] **Step 2: Run `git diff --check` and `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug`; require success with all tests passing.**
- [ ] **Step 3: Run `npm test` and `npm audit --omit=dev` in `marketplace-server`; require 13 tests and zero production vulnerabilities unless the unchanged upstream dependency state has changed.**
- [ ] **Step 4: Render the implemented Android layouts with native Robolectric graphics, inspect every image, and store JPEG/PNG copies outside the repository.**
- [ ] **Step 5: Review the complete diff against the spec, fix material gaps through failing tests, rerun verification, and commit `test: verify role-aware marketplace redesign`.**

