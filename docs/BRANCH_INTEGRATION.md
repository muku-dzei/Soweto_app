# Combined native Java Android app

The local `integration/all-features` branch combines the original branches without replacing the Java/XML Android implementation.

| Source | Features retained |
| --- | --- |
| master / feature/blue-white-theme | Blue-white theme, splash and role selection, customer/seller/admin demo sessions, seller dashboard, search and categories, trends, store hours, cart, checkout demo and account/notification dialog |
| Niiknaks | Local AI service, natural-language product search, assistant chat, category suggestions with manual override, price advice and AI-assisted listing form |
| feature/thembakuna305 | Seller profile/shelf design, camera/gallery listing form, Room database and observable product catalog |
| main | Original license |

Both listing forms now write to the same Room repository with the signed-in store name. New listings appear in the live feed and natural-language search. Room preserves store hours, and a version 1 → 2 migration retains existing products. Existing installations retain their catalog; fresh installations receive the combined sample catalog.

Navigation keeps Home, Trends, Sell (AI-assisted form), Ask AI and Profile. Profile's New Listing button and the seller dashboard's Add Listing button open the photo-enabled form. The avatar still opens account settings and account switching. Clothing also matches Fashion listings; Home and Food filters are retained alongside the theme branch's categories.

Camera output and selected gallery images are retained in app-owned files. Camera capture uses the system camera intent and FileProvider instead of requiring direct camera/storage permission.

## Build and checks

The app's source and tests are Java. Android layouts remain XML. Existing Gradle build configuration uses Kotlin DSL; no Kotlin app code was added. Java source compatibility remains 17, with the repository's pinned Java 25 Gradle daemon, Gradle 9.6 and Android Gradle Plugin 9.4.1. Compile/target SDK is 34; minimum Android API is 24.

From the checkout, with the Android SDK installed and `ANDROID_HOME` set:

```sh
bash gradlew --no-daemon --max-workers=2 :app:assembleDebug :app:test :app:assembleDebugAndroidTest :app:lintDebug
```

In the prepared cloud machine, use `python /workspace/toolchains/run.py gradle` in place of `bash gradlew` to activate its installed tools, writable Java home and verified proxy trust settings.

The Java regression suite covers real Android views in Robolectric, login roles, navigation, both listing entry points, AI edit suggestions/manual overrides, invalid price handling, listing ownership, live text/category filtering, natural-language search, Room persistence/migration, store-hour conversion, camera intent output and cart calculations. The arithmetic template test remains separately identified.

## Existing prototype limits

Login uses local demo sessions, not server authentication. The AI service uses local rules, not a configured external model. Checkout is a demo, not a payment integration. Profile shelf segment/search/expand controls retain their existing prototype behavior; they do not implement real stock management. Account notification toggles are local UI state. Physical camera capture, gallery provider behavior, payment services and on-device instrumentation need device validation; simulated Android tests do not establish those results.

No remote branch is overwritten or pushed by this integration.
