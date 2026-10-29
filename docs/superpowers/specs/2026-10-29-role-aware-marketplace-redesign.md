# Role-Aware Marketplace Redesign

## Intent

Make the attached six-screen Soweto Marketplace concept the visual and interaction standard for the Android app while keeping the existing Java/XML architecture, repositories, Room persistence, Market Guide service, cart behavior, and secured marketplace server. The app should feel like a local marketplace rather than an AI demonstration.

## Goals

- Preserve the supplied orange Soweto emblem as the launcher icon, splash/loadout identity, login identity, and compact in-app brand mark.
- Apply one coherent visual system across role selection, login, marketplace, Market Guide, listing, vendor shelf, cart, order review, and profile.
- Select account type before login. A login screen represents exactly one role and never displays customer/vendor switching tabs.
- Prevent customer sessions from seeing or opening seller shelf, inventory, listing, or publish controls.
- Give vendors a dedicated shelf and photo-first guided listing flow.
- Reduce visible AI terminology while retaining the current assistance service behind Market Guide, suggested category, search interpretation, and price guidance.
- Improve information density, photography, spacing, accessibility, feedback, and navigation consistency.

## Scope

This is a complete UI release using the current local/demo services. It does not add real authentication, payment-provider processing, production image storage, a web admin portal, or new server endpoints.

All Android production and test code introduced or modified by this redesign must be Java with Android XML resources. Do not introduce Kotlin, Jetpack Compose, or mixed-language UI code.

The UI release includes functional local persistence for listing drafts, stock quantity/status, pickup/delivery choices, favourites, customer addresses, seller notes, and demo order history. Room schema/model changes must migrate existing installed data safely. Seller ratings and aggregate performance totals remain clearly labelled sample/demo metrics until the backend supplies them.

## Visual standard

- Warm ivory backgrounds, deep forest green text/navigation, terracotta orange primary actions, sand surfaces, charcoal body text, and muted olive success states.
- Neutral input borders; terracotta appears on focus and primary actions rather than outlining every surface.
- Compact top bars, 14–18dp card corners, restrained shadows, consistent 8dp spacing increments, and subtle local geometric accents.
- Photography-led product presentation using the existing image loader and listing image sources. Image placeholders use the sand palette and preserve layout when offline.
- The emblem must not be replaced, redrawn, or used as a generic decorative pattern. It remains readable and uncropped.
- Remove prominent AI badges, robot/futuristic imagery, repeated sparkles, and “AI Pick/Ask AI/AI Price Advisor” wording.

## Role and authentication flow

1. Splash shows the supplied emblem and Soweto Marketplace wordmark.
2. Role selection offers **Continue as customer** and **Continue as vendor** as distinct cards. Administration remains an external secured market-office route and is not an in-app login choice.
3. Role selection passes a typed `UserRole` value to the packaged `ui.login.LoginActivity`.
4. Customer login shows customer copy, email/mobile, password, forgot-password, and customer registration only.
5. Vendor login shows vendor copy, business email/mobile, password, store name/vendor ID, forgot-password, and shop registration only.
6. Login never contains a role toggle. Back returns to role selection.
7. Missing or unsupported role input returns to role selection instead of defaulting silently to customer.
8. No credentials are prefilled or exposed.

## Role-aware navigation and authorization

- Customer bottom navigation: Home, Categories, Market Guide, Cart, Profile.
- Vendor bottom navigation: Home, Categories, Sell, Cart, My Store.
- Customer sessions must not see `Sell`, `My Store`, vendor shelf summaries, inventory controls, new-listing actions, or publish dialogs.
- `ProfileActivity` is role-aware: customer access renders the customer profile and vendor access renders My Store. Direct customer attempts to invoke explicit seller-only actions or listing destinations are rejected and routed to the customer profile/home with a clear message.
- Vendor sessions can open My Store, create listings, and manage inventory.
- Role checks occur at both navigation construction and destination entry, so hidden UI is not the only protection.
- Customer Profile is a customer account screen with order history, favourites, addresses, and an optional **Open a vendor account** call to action. That call to action starts registration; it does not grant seller access.
- Customer favourites, addresses, and demo order history are functional local data. Logout clears the active role and back stack so seller destinations cannot be reopened.

## Screen designs

### Marketplace

- Compact emblem/wordmark header, Soweto location, search, notifications/profile affordances.
- Horizontal category chips and a two-column product grid.
- Cards prioritize photo, product title, ZMW price, seller, location/rating, favourite, and compact add-to-cart action.
- Sections use human wording such as **Recommended nearby**, **Popular today**, and **New sellers**.

### Market Guide

- Rename Ask AI to Market Guide everywhere.
- Present natural-language search as helpful shopping guidance with interpreted request, suggestion chips, product results, and ordinary search/error/empty states.
- Do not show AI badges. A small explanatory note may say suggestions are based on the request and can be changed.

### New listing

- Vendor-only, photo-first flow with Photos, Details, Price, and Review stages.
- Camera and gallery actions remain supported.
- “Suggested category” and “Price guidance” are editable recommendations.
- Include stock quantity and pickup/delivery choices before review.
- Preserve draft values when moving between stages during the activity lifecycle.

### Vendor shelf

- Vendor identity and summary metrics, then Live, Drafts, Low stock, and Paused filters.
- Visual product thumbnails, stock/status chips, views/saves, overflow actions, and a clear Add New Listing action.
- Live, Drafts, Low stock, and Paused filters and listing state actions operate on locally persisted listing data rather than decorative fixtures.
- Customers never receive this layout.

### Cart and order review

- Cart groups products by seller, shows thumbnails and quantity controls, and offers local delivery or pickup.
- Review order is a separate UI state before final placement with seller notes, item summary, payment selection, and totals.
- Delivery choice and seller notes survive activity recreation and are included in locally persisted demo order history after placement.
- Until real payment and order endpoints exist, every payment option and confirmation clearly state **Demo** or **simulated** and never claim money or a server order moved.

### Profile

- Customer and vendor profiles are distinct layouts driven by role.
- Both show the emblem in the logout confirmation and return to role selection after logout.
- Customer profile has no seller shelf content.

## Motion and feedback

- Use short Material transitions, press states, skeleton/loading placeholders, cart count updates, and concise success feedback.
- Avoid continuous pulsing, decorative sparkle animation, and attention-grabbing AI effects.
- Respect reduced-motion expectations by keeping information available without animation.

## Accessibility and resilience

- Interactive targets are at least 48dp and have content descriptions.
- Text and controls meet accessible contrast; state is not communicated by colour alone.
- Layouts support scrolling, long product/store names, empty lists, offline image failures, and font scaling.
- Role authorization remains correct after recreation and back navigation.

## Approaches considered

1. **Refactor existing Java/XML screens — selected.** Preserves the tested architecture and merged features while allowing complete layout and navigation changes.
2. Full Jetpack Compose migration. Cleaner long-term component model, but too broad for this release and risky for the existing camera, Room, and dialog flows.
3. Hybrid XML/Compose migration. Incremental but leaves two visual systems and additional maintenance complexity.

## Acceptance criteria

- The launcher and splash use the supplied emblem, and the splash remains the app entry point.
- Selecting customer opens a customer-only login without vendor tabs or fields; selecting vendor opens a vendor-only login without customer tabs.
- Customer navigation and direct destination access expose no shelf, inventory, sell, or publish UI.
- Vendor navigation exposes Sell and My Store and can reach the guided listing and shelf.
- Listing drafts, stock, fulfilment, and status survive activity/process recreation and are reflected by functional vendor shelf filters and actions.
- Customer favourites, addresses, and demo order history persist locally and remain customer-only.
- Order review has tested forward/back behavior and restores the cart without losing notes or delivery selection.
- Logout clears the seller role and task history; direct seller intents are denied after logout or a session-role change.
- The obsolete root `LoginActivity` and duplicate manifest registration are removed; role selection explicitly opens `ui.login.LoginActivity`.
- Marketplace, Market Guide, listing, shelf, cart, review, and profile follow the attached design language.
- AI-facing copy is replaced by Market Guide, Suggested category, and Price guidance.
- Cart totals and quantity behavior remain correct, and checkout stays explicitly simulated.
- Existing Android and marketplace-server tests pass; new role/navigation tests cover both roles and invalid role input.
- Rendered screenshots are produced from the implemented Android layouts for review.

