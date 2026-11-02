# Soweto Marketplace Android Prototype

## Scope

This branch implements a device-local Android marketplace prototype in Java and XML. Customers and vendors have separate entry, authentication, navigation, data, and order views. The Node service remains a separate prototype and is not required to run the Android app.

## Implemented flows

- Role selection followed by one role-specific sign-in or registration screen
- Salted PBKDF2 password storage and persisted local sessions
- Customer marketplace, guided search, favourites, delivery address, cart, checkout, and order history
- Vendor shelf, photo-enabled listing creation, drafts, stock states, fulfilment options, and vendor-scoped order status updates
- Atomic checkout that validates availability, reduces stock, stores an order and its items, and clears the cart in one Room transaction
- Simulated payment labels throughout checkout; no real money or external order is created

## Architecture

Activities render Android XML views. Repositories own account, market, cart, customer, and checkout operations. Room is the local source of truth. `UserSession` persists only the current account pointer and restores the full account from Room. The local AI service provides deterministic category, price, and search guidance.

## Verification

The project is checked with `testDebugUnitTest`, `assembleDebug`, and `lintDebug`. Tests cover database migration, role isolation, account validation, password hashing, listing ownership, cart calculations, and transactional checkout rollback.

## Prototype limits

Payment, password recovery, notifications, remote synchronization, moderation, and production administration are not implemented. The debug APK is suitable for academic demonstration and usability review, not Play Store release.
