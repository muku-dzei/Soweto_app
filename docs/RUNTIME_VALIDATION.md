# Android and Java server runtime validation

Tested on 8 November 2026 using the actual **1.1.2-prototype / versionCode 4** debug APK on an Android 7.0/API 24 x86 emulator. API 24 is the supported minimum. This was an Android emulator running the installed APK, separately from the JVM/Robolectric suite. The environment used software emulation without KVM.

The full local journey and initial photo checks ran on 1.1.1-prototype/versionCode 3. After correcting a misleading checkout notice, the final 1.1.2 build was checked again through the connected journey; the existing camera draft also survived the APK upgrade. The local-v1.1.1 archive records the earlier UI, including its old checkout notice.

## Runtime defects found and fixed

Local registration failed on API 24 because its provider lacks `SecretKeyFactory("PBKDF2WithHmacSHA256")`. The earlier API 34 JVM tests did not expose this. Direct Android instrumentation reproduced the `NoSuchAlgorithmException` before the fix.

`PasswordHasher` now uses an RFC 8018 PBKDF2 implementation backed by Android's `HmacSHA256` only when the SHA-256 factory is unavailable. The native factory remains preferred. Both paths retain **120,000 iterations, a 256-bit key, a random 16-byte salt, UTF-8 passwords and the existing Base64 storage format**. Password comparison remains constant-time; there is no database migration or weaker-algorithm fallback. App changes are Java; the emblem, colour resources and day/night themes remain byte-identical to the previous design baseline.

Seven new JVM tests check independent vectors, Unicode, empty/NUL passwords, multiple blocks and native-provider compatibility. An independent review additionally compared 200 cases against the native JDK provider. Android instrumentation checks creation, correct/incorrect passwords, and an independently calculated Unicode hash. The API 24 registration journey was then rerun successfully.

The checkout notice previously claimed that no server order was created. Actual connected testing confirmed that an order is saved and tracked. `OrderReviewActivity` now explains the selected destination: shared-market storage when connected, device storage in local mode; payment remains simulated. This is a Java text correction and does not change checkout or payment processing.

## Observed results

| Check | Result |
|---|---|
| Android JVM/Robolectric tests | 110 passed; no failures, errors or skipped tests |
| Java server tests | 18 passed; no failures, errors or skipped tests |
| Debug APK and instrumentation APK builds | Passed |
| Android lint | Completed with no errors; 384 warnings remain |
| Local Android walkthrough | Passed: 27 screenshot checkpoints |
| Connected Android walkthrough | Passed: 33 screenshot checkpoints |
| Local process restart | Administrator session and vendor verification restored |
| API 24 password vector and gallery cancellation | Both selected instrumentation tests passed |
| Gallery import and photo persistence | PNG imported; saved draft/photo restored after process restart and source-file removal |
| Camera capture and saved draft | Emulated camera result returned; photo retained when saved draft was reopened |
| Independent live Java server walkthrough | 25 checks passed over 58 real HTTP requests, including persistence after server restart |

The local walkthrough used real registration and screen controls to create a vendor and draft, resume/publish/edit it, adjust stock, register a customer, search and inspect the product, add it to a cart, place a simulated pickup order, track it, fulfil it as the vendor, leave a completed-purchase review, and create a first local administrator to verify a vendor and add/remove a category. It did not insert these accounts or records through a test repository or database.

The connected walkthrough repeated this against a running Java/SQLite server with fresh accounts. It also checked that customer home/profile screens hide vendor shelf and selling controls, the Market Guide finds the actual listing within a ZMW 46 budget, and trader insights record the completed ZMW 45.50 sale while still reporting insufficient history for a projection. One emulator switched between roles; this does not establish operation on two physical phones or every LAN.

The separate HTTP walkthrough used independent vendor, customer, administrator and public clients. It checked photo upload/download equality, listing ownership, price/stock updates, server-calculated checkout totals, safe retries, conflicting/stale requests, fulfilment, reviews, verification, categories and activity records. It restarted the generated server distribution against the same SQLite file and confirmed sessions, images, stock, orders, ratings and administrative state persisted. All temporary server processes were stopped afterward. Credentials were generated for the checks and are excluded from published evidence.

Most remaining lint warnings concern hardcoded text, unused resources and text formatting/localisation. Lint completion is not a claim that those cleanup items have been resolved.

The successful photo import/capture checks used the real system picker and camera through normal UI input. The gallery image was copied into app storage; removing the original public fixture and restarting the app did not remove the saved photo. The AOSP camera first-run permissions/onboarding initially opened its standalone camera; capture was reopened after setup, confirmed with Done, saved, and resumed. Its photographed scene was emulated, so this does not establish physical-camera behavior.

## Reproduce the Android walkthrough

Use a disposable emulator: `pm clear` removes that emulator's app accounts and local records. Build from the repository root with the documented JDK/SDK requirements:

```bash
bash ./gradlew :app:testDebugUnitTest :server:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell pm clear com.example.sowetomarketplace
adb shell am instrument -w -r \
  -e class com.example.sowetomarketplace.RuntimePrototypeTest#localMarketplaceWalkthrough \
  com.example.sowetomarketplace.test/androidx.test.runner.AndroidJUnitRunner
```

Expect `OK (1 test)` and passed `RUNTIME_STEP` records. Inspect the instrumentation output: an `adb` exit code alone does not establish that assertions passed. Run each selected walkthrough with fresh app data. The current walkthrough includes the additional Guide, role-visibility and insights checks exercised in the 33-check connected run.

For connected operation, start the Java server as described in [server/README.md](../server/README.md), create a temporary administrator through its environment variables, clear the emulator app, and add `-e serverUrl http://10.0.2.2:8080 -e adminEmail YOUR_TEMPORARY_EMAIL -e adminPassword YOUR_TEMPORARY_PASSWORD` to the instrument command. Use your chosen server port and temporary test credentials. There is no default administrator password.

Other selected methods are `#passwordHashingWorksOnMinimumAndroid`, `#launchSmoke`, and `#photoPickerCancellationPreservesListing`. Screenshots/step JSON are written under the target app's external-files `runtime-evidence` directory and can be pulled with:

```bash
adb pull /sdcard/Android/data/com.example.sowetomarketplace/files/runtime-evidence
```

## Evidence and limits

- [Tested APK](artifacts/soweto-marketplace-proposal-complete-debug.apk)
- [Actual emulator screenshots and runtime evidence](artifacts/soweto-marketplace-device-checks.zip)
- [Machine-readable verification](artifacts/proposal-completion-verification.json)
- [Artifact checksums](artifacts/proposal-completion-checksums.sha256)

The device archive contains actual emulator captures with temporary test listings. The separate older proposal-completion screen archive contains 12 implemented-layout renders with demo fixtures; those renders are not emulator captures.

These checks support the tested prototype workflows. Physical camera hardware, vendor-specific Android builds, production deployment and every network/failure scenario have not been established by them. Payments remain simulated, and guidance/insights remain rules and arithmetic over marketplace records. Real payments, password recovery, push notifications, multilingual processing and public hosting remain outside this prototype.
