# Academic Quality Refactor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Reduce and restructure Soweto Marketplace into a clear, demonstrable Java/XML university project while preserving its working customer, vendor, listing, marketplace, cart, and demo checkout behavior.

**Architecture:** Remove superseded flows first, then give each screen one state source backed by existing repositories. Extract focused Java state/adapter classes only where they replace duplication or shrink oversized activities. Finish with an assessor-facing README, technical report, diagrams, committed screenshots, and measured verification evidence.

**Tech Stack:** Java 17, Android XML Views, AndroidX ViewModel/LiveData, Room, Material Components, Robolectric/JUnit, Node.js test runner.

**Spec:** `docs/superpowers/specs/2026-11-01-academic-quality-refactor-design.md`

## Global Constraints

- Preserve Java/XML; add no Kotlin or Compose implementation.
- Preserve the emblem, warm palette, customer/vendor access boundary, Market Guide, photo listing, Room persistence, cart, and explicit demo checkout.
- Do not add hardcoded credentials, a fake production authentication claim, real payments, or an admin portal.
- Reduce code through readable deletion and focused boundaries, not compressed formatting or unnecessary abstraction.
- Keep demonstration seed products clearly labelled and show the Node service as a separate prototype boundary.
- Describe Robolectric as JVM Android testing, not device instrumentation.

## Review Focus

- A customer directly opening vendor listing/profile routes must be redirected without seeing seller controls; covered in Task 2.
- Empty, negative, malformed, or recreation-restored listing values must remain validated and persist the intended fulfilment state; covered in Task 3.
- An empty cart and repeated demo-order action must not create invalid orders or imply real payment; covered in Task 5.
- Missing session/profile data must render safe empty states instead of fixture content or crashes; covered in Task 4.
- Missing server secrets and unauthorized listing creation must continue to fail closed; covered in Task 7.

---

### Task 1: Baseline, dead-flow inventory, and dependency cleanup

**Files:**
- Create: `docs/metrics/refactor-baseline.md`
- Modify: `app/build.gradle.kts`
- Delete after reference verification: `app/src/main/java/com/example/sowetomarketplace/ui/AddProductDialog.java`
- Delete after reference verification: `app/src/main/res/layout/dialog_add_product.xml`
- Delete after reference verification: `app/src/main/res/layout/bottom_sheet_sell.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/FeatureIntegrationTest.java`

**Interfaces:**
- Consumes: current passing Android and server test suites.
- Produces: a single guided listing route and a recorded baseline for final comparison.

- [ ] Record Java/XML file counts, line counts, largest files, dependencies, and current test totals in `refactor-baseline.md`.
- [ ] Add/adjust tests asserting every seller entry point opens `NewListingActivity` and no legacy dialog.
- [ ] Run the focused tests and confirm they fail while legacy entry points remain.
- [ ] Remove `showSellBottomSheet`, obsolete receipt code, `AddProductDialog`, their layouts/imports, and unused duplicate image/network dependencies after `rg` confirms no required references.
- [ ] Run `:app:testDebugUnitTest` and confirm all tests pass.
- [ ] Commit as `refactor: remove superseded marketplace flows`.

### Task 2: Role and session simplification

**Files:**
- Modify: `app/src/main/java/com/example/sowetomarketplace/data/model/UserSession.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/MainActivity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/auth/RoleContract.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/auth/RoleGuard.java`
- Test: `app/src/test/java/com/example/sowetomarketplace/RoleAccessTest.java`

**Interfaces:**
- Consumes: `UserSession.UserRole.CUSTOMER` and `SELLER`.
- Produces: two-role session API with `loginAsCustomer`, `loginAsSeller`, `logout`, and explicit seller guards.

- [ ] Add tests proving admin is unavailable, invalid/missing roles return to selection, customers cannot launch listing, and logout clears authentication.
- [ ] Run the focused test and confirm the obsolete admin path causes failure.
- [ ] Remove `ADMIN`, `loginAsAdmin`, admin badge handling, and any unreachable admin copy; keep persisted invalid-role recovery safe.
- [ ] Run role and full Android tests.
- [ ] Commit as `refactor: simplify marketplace role model`.

### Task 3: Guided listing state and validation

**Files:**
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/listing/ListingDraftViewModel.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/listing/ListingValidator.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/listing/NewListingActivity.java`
- Modify: `app/src/main/res/layout/activity_new_listing.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/ListingAndGuideTest.java`

**Interfaces:**
- Produces: `ListingValidator.Result validate(String title, String price, String stock, boolean pickup, boolean delivery)` and ViewModel form state for all listing fields.
- Produces: `Product ListingDraftViewModel.toProduct(String sellerName, String imageUri, boolean draft)` after successful validation.

- [ ] Add tests for blank title, malformed/non-positive price, negative stock, no fulfilment method, state recreation, and saved pickup/delivery/draft status.
- [ ] Run focused tests and confirm the new validation/state tests fail.
- [ ] Implement `ListingValidator`, make the ViewModel the single form-state owner, and reduce the Activity to view/result wiring and repository submission.
- [ ] Move remaining visible listing copy to string resources and keep human-assistance wording.
- [ ] Run focused and full Android tests.
- [ ] Commit as `refactor: centralize guided listing state`.

### Task 4: Repository-backed customer profile and vendor shelf

**Files:**
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/profile/ProfileViewModel.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/profile/VendorListingAdapter.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/ProfileActivity.java`
- Replace: `app/src/main/res/layout/activity_profile.xml`
- Modify: `app/src/main/res/layout/activity_customer_profile.xml`
- Create: `app/src/main/res/layout/item_vendor_listing.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/ProfileAndCheckoutTest.java`

**Interfaces:**
- Produces: `LiveData<ProfileViewModel.CustomerState> customerState` and `LiveData<ProfileViewModel.VendorState> vendorState`.
- Produces: `void setVendorFilter(ProfileViewModel.VendorFilter filter)` for `ALL`, `LOW_STOCK`, `DRAFT`, and `PAUSED`.

- [ ] Add tests for empty customer state, persisted favourites/address/orders, seller-only controls, persisted vendor rows, filters, and both logout confirmations.
- [ ] Run focused tests and confirm fixture-driven profile behavior fails them.
- [ ] Implement `ProfileViewModel`, replace the hardcoded 34 KB shelf layout with a RecyclerView and summary cards, and bind customer state to existing repositories.
- [ ] Implement the focused adapter and retain the emblem/sign-out behavior.
- [ ] Run focused and full Android tests.
- [ ] Commit as `refactor: replace profile fixtures with persisted state`.

### Task 5: Cart and demo checkout state

**Files:**
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/cart/CheckoutViewModel.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/cart/CartActivity.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/ui/cart/OrderReviewActivity.java`
- Simplify: `app/src/main/res/layout/activity_cart.xml`
- Modify: `app/src/main/res/layout/activity_order_review.xml`
- Test: `app/src/test/java/com/example/sowetomarketplace/ProfileAndCheckoutTest.java`

**Interfaces:**
- Produces: ViewModel setters for fulfilment, address, notes, and simulated payment and `DemoOrderEntity buildDemoOrder(String customerEmail, CartRepository cart)`.

- [ ] Add tests for empty cart, total formatting, pickup versus delivery, state recreation, single demo-order submission, persistence, and explicit no-real-payment copy.
- [ ] Run focused tests and confirm state/repeated-action tests fail.
- [ ] Implement `CheckoutViewModel`, remove hidden duplicate payment UI from cart XML, and make order review the sole checkout state owner.
- [ ] Disable order submission after the first click and clear cart only after confirmation.
- [ ] Run focused and full Android tests.
- [ ] Commit as `refactor: simplify demo checkout flow`.

### Task 6: Marketplace activity decomposition and resources

**Files:**
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/marketplace/ProductAdapter.java`
- Create: `app/src/main/java/com/example/sowetomarketplace/ui/marketplace/MarketplaceViewModel.java`
- Modify: `app/src/main/java/com/example/sowetomarketplace/MainActivity.java`
- Modify: `app/src/main/res/values/strings.xml`
- Modify/delete: unused `app/src/main/java/com/example/sowetomarketplace/ui/components/*` and `motion/*` after reference checks.
- Test: `app/src/test/java/com/example/sowetomarketplace/MarketplaceUiTest.java`

**Interfaces:**
- Produces: marketplace feed/filter state and a focused product adapter with cart/favourite callbacks.

- [ ] Add tests for customer/vendor navigation, grid feed, category filtering, Market Guide copy, cart actions, and empty feed.
- [ ] Run focused tests and capture the failing boundary before extraction.
- [ ] Move adapter/filter state out of `MainActivity`, centralize visible strings, and remove unreferenced custom views/motion helpers/resources.
- [ ] Run focused and full Android tests.
- [ ] Commit as `refactor: focus marketplace screen responsibilities`.

### Task 7: Server and security clarity

**Files:**
- Modify only if reduction is supported by tests: `marketplace-server/src/*.js`
- Modify: `marketplace-server/README.md`
- Test: `marketplace-server/test/*.test.js`

**Interfaces:**
- Preserves environment-only `INTERNAL_SECRET`, seller token mapping, allowlisted CORS, and versioned API behavior.

- [ ] Add or retain tests for missing/short secret, unauthorized writes, seller identity derivation, invalid input, CORS, timeout, malformed upstream response, and unavailable core.
- [ ] Run `npm test` before changes and record the passing baseline.
- [ ] Remove only proven duplication, document that Android does not yet consume this prototype, and keep all secrets environment-provided.
- [ ] Run `npm test` and `npm audit --omit=dev`.
- [ ] Commit as `docs: clarify server prototype boundary` or `refactor: simplify server boundary` if source changes.

### Task 8: Academic documentation and evidence

**Files:**
- Create: `README.md`
- Create: `docs/TECHNICAL_REPORT.md`
- Create: `docs/images/*.jpg`
- Create: `docs/metrics/refactor-results.md`
- Modify: `docs/BRANCH_INTEGRATION.md` if stale.

**Interfaces:**
- Consumes: final architecture, verification results, screenshots, and baseline metrics.
- Produces: the assessor entry point and repeatable demonstration guide.

- [ ] Write the root README with context, problem, objectives, role-based features, technology rationale, Mermaid architecture, Android Studio setup, test commands, demo script, security, limitations, and future work.
- [ ] Write the technical report with requirements traceability, architecture/data model, implementation decisions, test-level distinctions, and honest Android/server separation.
- [ ] Generate screenshots from final implemented layouts and commit selected JPEGs under `docs/images/`.
- [ ] Record final counts and before/after differences without arbitrary reduction claims.
- [ ] Verify every documentation command and link.
- [ ] Commit as `docs: add university assessment package`.

### Task 9: Final verification and review

**Files:**
- Modify only files required by review findings.

**Interfaces:**
- Produces: clean branch, debug APK, screenshot archive, and final evidence.

- [ ] Run `python /workspace/toolchains/run.py gradle --no-daemon --max-workers=2 :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`; require success.
- [ ] Run `npm test && npm audit --omit=dev`; require all tests pass and zero known vulnerabilities.
- [ ] Run searches for Kotlin/Compose additions, hardcoded credentials, obsolete admin paths, retired listing layouts, placeholder copy, unreferenced dependencies, and `git diff --check`.
- [ ] Compare baseline/final metrics and inspect the largest remaining files for single responsibility.
- [ ] Request a fresh whole-branch review against the design and fix every Critical or Important finding with a focused failing test where behavior changes.
- [ ] Repeat verification, regenerate the APK/archive, and commit final fixes as `fix: complete academic quality review` when needed.

