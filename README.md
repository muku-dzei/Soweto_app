# Soweto Marketplace

Soweto Marketplace is an Android marketplace written in Java and XML, with a Java shared server. Customers can find local products, compare listed prices, place simulated orders and review completed purchases. Traders manage their own listings, stock and fulfilment. Administrators manage seller verification, categories and activity records.

The existing Soweto emblem, colour resources and themes are preserved. This implementation follows the corrected **Market Connect Soweto** proposal; [the requirements matrix](docs/PROPOSAL_IMPLEMENTATION.md) distinguishes working features from future capabilities.

## What is included

- Customer, Trader/Vendor and Administrator entry, password-based accounts and role checks.
- Photo listings with editable category, price per piece/kg/bag/litre, stock, location, operating hours and pickup/delivery options; saved drafts can be resumed without creating a duplicate listing.
- Keyword/category/price/availability search and an English Market Guide that translates supported natural-language requests into filters.
- Product details with public seller identity, actual verification status and submitted review averages.
- Quantity-aware price comparison with available offers, selling units, update dates and explicit insufficient-data messages.
- Persistent customer carts, order review, pickup/delivery totals, simulated cash/mobile-money choices and per-item tracking.
- Vendor fulfilment updates, completed-purchase reviews, sales summaries, low-stock information and history-based demand estimates.
- A persistent Java/SQLite server for separate devices, plus a separate device-local demo.

Payments are simulated: neither cash nor mobile-money selection transfers funds. Guidance uses deterministic rules and recorded marketplace data; this build has no live language-model service or multilingual translation.

## Technology and build requirements

| Area | Implementation |
|---|---|
| Android source | Java 17 and XML Views; AndroidX and Material Components |
| Android storage | Room v6; account/connection settings in SharedPreferences |
| Shared server | Java 17, JDK HttpServer, JDBC SQLite and Gson |
| Images | Android camera/gallery and Coil; shared uploads stored by the server |
| Tests | JUnit, Robolectric, Espresso on Android, and real HTTP/server integration tests |
| Build | Gradle 9.6; Gradle daemon JDK **25** |
| Android versions | Minimum SDK 24; compile/target SDK **34** |

Java 17 is the source/bytecode target. The repository's `gradle/gradle-daemon-jvm.properties` selects JDK 25 for Gradle itself. A generated server distribution can run on Java 17 or later.

## Open in Android Studio

1. Install Android Studio, JDK 25 and Android SDK Platform 34.
2. Clone `https://github.com/muku-dzei/Soweto_app.git` or open the supplied checkout, then open the repository root.
3. Set **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** to JDK 25. Allow Gradle sync to download the declared dependencies and build tools.
4. Start an emulator, preferably Android 14/API 34, or connect an Android device with USB debugging.
5. Run the `app` configuration. The app opens role selection after the splash screen.

## Local demo or shared market

On the role screen, select **Choose local or shared market**. Changing markets signs you out. The local demo and each server address use separate Room databases; accounts and listings are not automatically migrated between them.

| Mode | Where the marketplace records live | Appropriate demonstration |
|---|---|---|
| **Use local demo** | This device's Room database | Offline flow review; switch roles on the same device |
| **Connect to shared market** | Your Java server's SQLite database; Room holds a device cache | A trader and customer using different devices |

Built-in examples support local demo purchases and simulated tracking; they do not represent real sellers or payments. Create an owned Vendor listing to demonstrate fulfilment between separate vendor and customer accounts.

Local demo accounts are created on that device. To create the first local administrator, choose **Market administrator** while in local mode and complete the initial setup form with your own name, email and password. Later administrator visits use sign-in. Public Customer/Trader registration cannot grant administrator access.

For the shared market, create Customer and Trader accounts after connecting to the server. Its administrator is initialized by the server operator through environment variables, as described below. There is no default administrator password.

Favourites, the saved delivery address and the working cart remain device-local and account-scoped. Shared accounts, products/photos, orders, fulfilment statuses, reviews and administration records are server-backed. Connected mutations report server errors; they do not silently create a separate local order or listing.

## Run the Java shared server

From the repository root, with JDK 25 selected for Gradle:

```bash
bash ./gradlew :server:test :server:installDist
export MARKET_DB="$PWD/server/data/marketplace.sqlite"
export MARKET_HOST=0.0.0.0
export MARKET_PORT=8080
server/build/install/server/bin/server
```

Keep the same `MARKET_DB` path across restarts to retain records. The server starts with categories; publish a Trader listing to populate a new shared market. Check `http://localhost:8080/health` on the server computer.

To bootstrap a shared-market administrator, set both variables before starting the server; choose your own email and enter the password interactively:

```bash
export MARKET_ADMIN_EMAIL='your-admin@example.com'
read -r -s -p 'Initial administrator password: ' MARKET_ADMIN_PASSWORD
export MARKET_ADMIN_PASSWORD
server/build/install/server/bin/server
```

Bootstrap does not replace an existing password or promote an existing Customer/Trader. See [server/README.md](server/README.md) for configuration, API details, persistence and administrator setup.

For two physical devices, connect both and the server computer to the same reachable LAN, allow the configured server port through the computer's firewall, and enter the same computer address in each app, for example `http://192.168.1.10:8080`. An Android emulator on the server computer uses `http://10.0.2.2:8080`. A phone's `localhost` points to the phone itself.

The debug app accepts local-network HTTP addresses; HTTPS is required for nonlocal addresses. The supplied server runs on your computer. Public hosting instructions and a persistent Docker deployment template are supplied in [the hosting guide](docs/PUBLIC_HOSTING.md). No public service has been deployed; app-store publication remains separate.

## Build and verify

On macOS/Linux:

```bash
bash ./gradlew :app:testDebugUnitTest :server:test :app:assembleDebug :app:lintDebug
```

On Windows:

```bat
gradlew.bat :app:testDebugUnitTest :server:test :app:assembleDebug :app:lintDebug
```

The generated APK is `app/build/outputs/apk/debug/app-debug.apk`. Test reports are under `app/build/reports/tests/testDebugUnitTest/` and `server/build/reports/tests/test/`; lint produces `app/build/reports/lint-results-debug.html`. Final verification results belong in [the implementation record](docs/PROPOSAL_IMPLEMENTATION.md#verification-record).

Prepared deliverables:

- [Owner login and vendor insights setup](docs/OWNER_ACCESS.md)
- [Profile/owner-access screenshots and checks — 1.1.4](docs/artifacts/soweto-marketplace-1.1.4-checks.zip)

Use the [latest APK and release record](docs/LATEST_APK.md) for marketplace ownership fixes, expanded catalog, shared-hosting setup and profile/owner-access fixes. Earlier versioned artifacts and verification records describe their original builds.

- [Latest actual screenshots and checks — 1.1.6](docs/artifacts/soweto-marketplace-1.1.6-checks.zip)
- [Matching Java server — 1.1.5](docs/artifacts/soweto-java-shared-server-1.1.5.zip)

- [Latest debug APK — 1.1.6](docs/artifacts/soweto-marketplace-1.1.6-debug.apk)
- [Public hosting setup](docs/PUBLIC_HOSTING.md) · [Downloadable PDF](docs/artifacts/soweto-public-hosting-guide.pdf)
- [Earlier layout-render archive (demo fixtures)](docs/artifacts/soweto-marketplace-proposal-complete-screens.zip)
- [Actual Android emulator screenshots and runtime checks](docs/artifacts/soweto-marketplace-device-checks.zip)
- [Runtime validation and Android 7 registration fix](docs/RUNTIME_VALIDATION.md)
- [Prebuilt Java shared server](docs/artifacts/soweto-java-shared-server.zip) — Java 17 or later; configure it using [the server guide](server/README.md)
- [Technical report and architecture](docs/TECHNICAL_REPORT.md)
- [FR1–FR8 traceability and review walkthrough](docs/PROPOSAL_IMPLEMENTATION.md)

## Repository guide

```text
app/                         Java/XML Android app and JVM tests
server/                      Current Java shared server and HTTP tests
marketplace-server/          Historical Node prototype; not used by this app
Soweto_app/                  Historical project material
docs/                        Reports, design history and delivery artifacts
docs/data/sellers.csv        Research/demo seller dataset
```

The older `marketplace-server/` Node experiment is retained as history. It is separate from the Java server used by the current Android application. Older design boards and prototype APKs in `docs/` describe earlier states; use the proposal-completion artifacts linked above for this implementation.

## Practical limits

The Market Guide supports English rules and a bounded product/unit/budget vocabulary. It explains listed prices and availability, rather than inferring product quality or a seller's reason for charging more. A demand projection needs completed purchases on at least three distinct UTC order dates within the last seven days; otherwise the UI reports insufficient history. It is an arithmetic estimate, not a validated machine-learning forecast.

There is no real payment gateway, password recovery, push notification service, in-app chat, delivery routing or deployed public service. Favourites/addresses/carts do not synchronize across devices. Images uploaded to the shared market must be JPEG/PNG/WebP and at most 2 MiB. The package name remains `com.example.sowetomarketplace`; the provided APK is a debug academic build.

## License

[MIT License](LICENSE).
