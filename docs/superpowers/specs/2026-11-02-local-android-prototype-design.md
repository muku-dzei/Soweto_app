# Local Android Prototype Design

## Intent

Turn Soweto Marketplace into a coherent, fully demonstrable Android prototype that works offline on one device. Customer and Vendor users must be able to create accounts, sign in, use their role-specific features, persist marketplace activity, and complete a simulated order flow without relying on the separate Node prototype.

## Goals

- Java 17 and Android XML Views only.
- Room is the source of truth for accounts, products, favourites, addresses, orders, and vendor order status.
- SharedPreferences stores only the active local session identifier and role.
- Customer and Vendor registration and password verification work locally.
- Customers cannot open vendor listing or shelf actions.
- Vendors can create, edit, publish, pause, draft, and monitor stock for their own listings.
- Customers can browse/search/filter products, save favourites, manage an address, use a cart, choose delivery or pickup, add seller notes, and place simulated orders.
- Vendors can view orders containing their products and update fulfilment status.
- All screens provide honest empty, validation, loading, and error states.
- The emblem and approved warm marketplace design remain intact.

## Non-goals

- Production authentication, password recovery email, biometric login, or cloud account synchronization.
- Real payment processing.
- Admin login or admin portal.
- Multi-device synchronization.
- Android-to-Node integration in this phase.
- Kotlin or Compose migration.

## Account model

`AccountEntity` stores a generated account ID, normalized email, display name, role, optional store name, password salt, password hash, and creation time. Email is unique case-insensitively. Roles are limited to `CUSTOMER` and `SELLER`.

Passwords are never stored as plain text. The app uses PBKDF2-HMAC-SHA256 with a random per-account salt and a documented iteration count suitable for the prototype. Registration requires a valid email and a password of at least eight characters. Vendor registration also requires a store name. Normalized email is globally unique: one email belongs to exactly one Customer or Vendor role. Duplicate email registration returns a clear error, and a user who needs both roles registers two email addresses.

The local-security limitation is stated in the README: device-local password hashing demonstrates correct credential handling but does not replace server-side authentication.

PBKDF2-HMAC-SHA256 support will be verified on the minimum API 24 test target. The implementation will not silently fall back to a weaker algorithm.

## Session and access

After successful registration or sign-in, SharedPreferences stores the account ID and role. `UserSession` restores public account details from Room and exposes authenticated Customer or Vendor state. Logout clears the session without deleting account data.

Session restoration is asynchronous: the splash screen waits for the Room account lookup before choosing authenticated or role-selection navigation. A login attempted through the wrong selected role fails with a clear role-mismatch message.

Role guards redirect unauthenticated users to role selection and redirect Customers away from vendor-only activities. Vendor controls are absent from Customer layouts and navigation.

## Listings

Each product belongs to a vendor account ID and includes title, description, category, price, image URI, stock, status, pickup availability, delivery availability, seller location, and timestamps. Status values are `DRAFT`, `LIVE`, `LOW_STOCK`, and `PAUSED`.

The photo workflow retains an app-owned camera file or copies a gallery image into app-owned storage. Vendors can create, edit, save drafts, publish, pause, and update stock. Only `LIVE` and `LOW_STOCK` products with positive stock appear in the Customer feed.

## Customer activity

Favourites are keyed by customer account and product. Each Customer has one editable delivery address. Cart state is persisted locally by customer so it survives process recreation and app restart.

Customer marketplace cards show real product state from Room. Search and filters operate on persisted products. Empty search, favourites, and cart screens explain the next available action.

## Orders

Checkout creates one local order plus order items captured from the cart at purchase time. The order stores customer, address or pickup location, fulfilment method, simulated payment method, note, subtotal, delivery fee, total, creation time, and status.

If a cart contains products from multiple vendors, order items retain their vendor IDs. A Vendor order view shows only items belonging to that vendor. Vendor status updates use `PLACED`, `ACCEPTED`, `READY`, and `COMPLETED`. Customers see the combined order and current item/vendor status.

Checkout offers only fulfilment methods supported by every item in the cart. Fulfilment status is stored per vendor group/order item so one vendor cannot change another vendor's status. Seed products use a null/system owner, remain read-only, and do not appear in a registered vendor's order queue.

Order submission is idempotent for a single review screen: the button disables after the first accepted tap. Stock is reduced transactionally and the cart clears only after the local order transaction succeeds. Checkout fails clearly if stock changed or an item is no longer available.

The Room transaction atomically re-checks stock, decrements every product, inserts the order and its items, and clears the customer's cart. Any failure rolls back the entire operation. Persisted monetary totals use integer minor units; legacy `double` product values are converted at the repository boundary.

Payment remains explicitly simulated. No card or Mobile Money secret is collected or stored.

## UI flow

1. Splash with the approved emblem.
2. Choose Customer or Vendor.
3. Sign in or create an account for the chosen role; no role tabs appear inside the form.
4. Customer enters marketplace; Vendor enters marketplace with Sell and My Store controls.
5. Role-specific profile, listing, cart, and order screens read their state from Room-backed ViewModels.

The proposed Canva-style boards remain visual direction rather than acceptance screenshots. Final evidence will use screenshots rendered from the implemented layouts.

## Architecture

- Activities own lifecycle, navigation, permissions, and simple view binding.
- ViewModels own form and screen state across configuration changes.
- Repositories own Room access and transactions.
- Validators and password hashing are small Java services with deterministic unit tests.
- RecyclerView adapters render product, vendor listing, cart, and order rows.

Extraction is used when it removes duplication or gives one clear state owner. The prototype avoids layers that add code without behavior.

## Migration and demonstration data

The Room database gains explicit migrations. Existing local products remain available. A small labelled seed catalogue is inserted only when no products exist, allowing an assessor to browse immediately. No default account or password is created.

Migrations from existing schema versions preserve products. Legacy email-keyed customer state that cannot be tied safely to a new account is explicitly cleared rather than assigned to an invented account; migration tests document that decision.

## Error handling

- Duplicate registration, invalid credentials, invalid listing data, missing fulfilment, insufficient stock, unavailable image access, and empty checkout are shown inline or with concise dialogs.
- Repository writes return success/failure results rather than assuming completion.
- Database work runs off the main thread.

## Verification

- Unit tests for email normalization, password hashing, registration, duplicate users, invalid credentials, role guards, listing validation, ownership, feed visibility, cart persistence, totals, stock transactions, order persistence, vendor order filtering, and status changes.
- Robolectric screen tests for role-specific navigation, account forms, empty states, listing form, cart, and order review.
- Room migration tests for every schema path.
- `testDebugUnitTest`, `assembleDebug`, and `lintDebug` must pass.
- The Node test suite remains green even though it is not used by Android.
- Final screenshots and APK are generated from the verified implementation.

## Deliverables

- Working local Android prototype on the feature branch.
- Debug APK and implemented-screen screenshots.
- Updated README and technical report with demo credentials created by the user during registration, not committed defaults.
- Before/after functionality and known-limitations list.

