# Academic Quality Refactor Design

## Intent

Prepare Soweto Marketplace for review by lecturers, supervisors, and other university personnel. The project should be easy to understand, demonstrate, build, and assess. The refactor must reduce code and duplication while preserving the approved marketplace behavior and visual identity.

## Goals

- Preserve the Java and XML Android implementation.
- Preserve the orange emblem, warm marketplace palette, customer/vendor role boundary, Market Guide, photo listings, local persistence, vendor shelf, cart, and demo checkout.
- Remove superseded UI flows, unused code, misleading fixtures, and duplicated validation or checkout logic.
- Reduce the responsibilities and size of large activities.
- Make state ownership and data flow clear through ViewModels, repositories, and focused UI classes.
- Centralize user-facing text and repeated constants.
- Give assessors a clear root README covering the problem, objectives, architecture, data model, setup, testing, security, limitations, and demonstration flow.
- Keep tests meaningful and focused on role security, persistence, listing, cart, and checkout behavior.

## Non-goals

- Real payment processing.
- Production authentication or password storage.
- A production admin portal.
- Deployment of the Node prototype or a new Java/MySQL backend.
- Replacing Java/XML with Kotlin or Jetpack Compose.
- Adding features solely to increase source-code volume.

## Anti-goals

- Hiding prototype limitations from reviewers.
- Adding comments that merely repeat the code.
- Creating layers with no distinct responsibility.
- Reducing line count through compressed or unreadable formatting.
- Breaking working flows to achieve a cleaner-looking class diagram.

## Chosen approach

The user selected all three proposed levels, implemented as a staged comprehensive refactor:

1. **Consolidate:** remove retired listing, seller-sheet, receipt, and unused admin paths; remove hardcoded fixture UI where repository-backed UI exists.
2. **Restructure:** move screen state and business decisions out of oversized activities into focused Java ViewModels, coordinators, adapters, and reusable helpers. Retain Room repositories as the data boundary.
3. **Present:** add academic documentation and diagrams, consistent resources, setup instructions, test evidence, and an honest limitations section.

This staged approach retains behavior after every step and allows verification after each structural change.

## Android structure

### Activities

Activities will own Android lifecycle, navigation, result launchers, and view binding only. They will delegate filtering, validation, totals, and display-state construction.

Simple view rendering and event wiring may remain in Activities when extraction would add more code than clarity. The aim is focused responsibility and readable code, not layers for their own sake.

- `MainActivity`: marketplace navigation, feed observation, and screen-level events.
- `ProfileActivity`: choose customer or vendor presentation and delegate each profile's state.
- `NewListingActivity`: camera/gallery integration and form rendering; validation and draft construction move to a focused listing component/ViewModel.
- `CartActivity`: render cart and navigate to review.
- `OrderReviewActivity`: render and persist an explicit demo order.

### ViewModels and focused helpers

- Marketplace/feed state and filters will have a single owner.
- Listing form state will include title, description, category, price, stock, pickup, delivery, and image URI.
- Vendor shelf filters will operate on persisted products and produce display rows rather than coexist with hardcoded products.
- Customer profile state will expose favourites, address, and demo orders from repositories.
- Checkout state will hold fulfilment, address, notes, and simulated payment selection across navigation/recreation where practical.
- Shared validation and formatting will be extracted only when used in more than one place or when it represents a business rule.

### Resources

- Move visible strings into `strings.xml`.
- Retain semantic color resources and remove obsolete AI or blue-era aliases only when no longer referenced.
- Replace oversized fixture layouts with concise RecyclerView/card layouts backed by real state.
- Retain clearly labelled seed marketplace products where they support a repeatable demonstration.
- Keep accessibility descriptions and touch target sizes.

## Data and security boundaries

- Room remains the local source for products, favourites, addresses, and demo orders.
- SharedPreferences remains the prototype session store, clearly documented as unsuitable for production credentials.
- No admin password will be introduced. The unused Android admin role and login helper will be removed unless a tested feature requires them.
- The Node server continues to receive secrets through environment variables. No secret or credential default will be committed.
- The README will distinguish demo authentication and simulated checkout from production-ready security.
- Acceptance checks will confirm that no hardcoded credential or admin backdoor is introduced. The prototype accepts any non-empty customer/vendor password and will state that limitation plainly.

## Server structure

The small Node gateway/core prototype will retain its current separation. Refactoring will remove duplication only where tests prove equivalence. Its README content will be incorporated into or linked from the root project documentation. Existing authorization, validation, CORS, and failure-handling tests remain required.

The Android client does not currently consume the Node prototype. Diagrams and documentation will present it as a separately tested integration boundary and will not claim end-to-end server integration.

## Academic presentation

The root README will include:

- Project title, context, problem statement, and measurable objectives.
- Feature list separated into customer, vendor, and shared capabilities.
- Architecture diagram and concise explanation of Android, Room, suggestion service, and server prototype boundaries.
- Data model summary.
- Technology choices and their rationale.
- Android Studio setup and run instructions.
- Test commands and current results.
- Demonstration script for an assessor.
- Security and privacy discussion.
- Known limitations and recommended future work.
- Screenshots generated from implemented layouts.

An additional short technical report may be added under `docs/` if the README would otherwise become difficult to scan.

Selected final screenshots will be committed under `docs/images/` so documentation links remain stable. The current `com.example.sowetomarketplace` package name will remain because a package-wide rename adds risk without improving the demonstrated behavior; this limitation can be listed as future release preparation.

## Verification

- Run Android unit tests after every consolidation stage.
- Run `assembleDebug` and `lintDebug` after structural work.
- Run server tests and dependency audit.
- Search the final diff for Kotlin/Compose additions, duplicate retired screens, hardcoded credentials, obsolete admin code, and unfinished placeholder copy.
- Compare source counts and largest-file sizes before and after; reduction is evidence, not a target that overrides readability.
- Verify and remove unused dependencies, including duplicate image-loading libraries, after reference and build checks.
- Describe Robolectric tests as JVM Android tests and keep them distinct from device instrumentation tests.
- Conduct a final review against this design and regenerate screenshots from the final layouts.

## Deliverables

- Refactored Java/XML source on the feature branch.
- Updated tests and clean build/lint/server verification.
- Root academic README and supporting architecture documentation.
- Updated screenshots, debug APK, and a concise before/after reduction report.

