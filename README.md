# Soweto Marketplace

Soweto Marketplace is a Java/XML Android marketplace prototype for discovering local products and helping small vendors manage listings. The project demonstrates role-aware mobile flows, local persistence, marketplace guidance, cart handling, and a clearly labelled simulated checkout.

> **Academic prototype:** authentication and payment are demonstrations. The app does not store a real admin password, process real payments, or claim production-ready security.

## Current interface

The latest role-aware implementation is maintained on the [`feature/role-aware-ui-redesign`](https://github.com/muku-dzei/Soweto_app/tree/feature/role-aware-ui-redesign) branch. It includes:

- An orange Soweto Marketplace emblem and warm ivory, green, and terracotta visual system
- Separate Customer and Vendor entry and login flows
- Customer marketplace, Market Guide, profile, favourites, address, cart, and demo-order flows
- Vendor shelf, photo-enabled listings, drafts, stock status, pickup, and delivery options
- Room persistence for accounts, listings, carts, orders, favourites, and addresses
- Atomic local checkout with stock validation, order items, and rollback on failure
- Customer order history and vendor-scoped order fulfilment updates
- An explicit **demo-only** order review with no real payment
- JVM Android tests, Android lint checks, and a separately tested Node gateway/core prototype

Design proposal boards in the project documentation are labelled **implementation pending**. They illustrate the planned academic-quality refactor and should not be mistaken for screenshots of the current APK.

## Technology

| Area | Technology |
|---|---|
| Android application | Java 17 and XML Views |
| UI components | AndroidX and Material Components |
| Local data | Room and SharedPreferences |
| Images | Coil |
| Android tests | JUnit and Robolectric |
| Server prototype | Node.js, Express, and `node:test` |

Android configuration:

- Minimum SDK: 24
- Compile SDK: 34
- Target SDK: 34
- Required JDK: 17

## Run in Android Studio

1. Install Android Studio and Android SDK 34.
2. Select **Get from VCS** and clone:

   ```text
   https://github.com/muku-dzei/Soweto_app.git
   ```

3. For the latest role-aware UI, check out the feature branch:

   ```bash
   git fetch origin
   git switch --track origin/feature/role-aware-ui-redesign
   ```

4. Open the repository root in Android Studio.
5. Allow Gradle sync to finish and select JDK 17 if prompted.
6. Create or start an Android emulator. Android 14 / API 34 is recommended.
7. Select the `app` run configuration and press **Run**.

The app starts with the emblem, followed by Customer or Vendor role selection. Create an account on the device, then sign in with that account. Passwords are salted and hashed locally. Accounts are not connected to a production identity service.

## Build and test

macOS or Linux:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

Windows PowerShell or Command Prompt:

```bat
gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

The debug APK is created at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

To test the separate server prototype:

```bash
cd marketplace-server
npm install
npm test
```

See [marketplace-server/README.md](marketplace-server/README.md) for its environment variables and API boundary. The Android application currently uses local repositories and does not yet consume this Node prototype end to end.

## Repository guide

```text
app/                         Android application
marketplace-server/          Separately tested Node prototype
docs/                        Design, integration, and planning documents
docs/data/sellers.csv        Seller research/demo dataset
gradle/                      Gradle wrapper configuration
```

The seller CSV that previously appeared as the GitHub README has been preserved at [docs/data/sellers.csv](docs/data/sellers.csv).

## Security and limitations

- Customer and Vendor accounts are stored locally in Room; passwords are salted and hashed with PBKDF2.
- Password recovery and cross-device accounts require a future connected identity service.
- There is no implemented admin login or admin password.
- Checkout is simulated and never transfers money.
- Server secrets and seller tokens must be supplied through environment variables.
- The Node listing store is currently in memory.
- The Android package identifier still uses `com.example.sowetomarketplace` and should be changed before production publication.

## License

This repository is distributed under the [MIT License](LICENSE).
