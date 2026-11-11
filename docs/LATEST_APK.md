# Latest APK: 1.1.3-prototype

VersionCode 5 packages the buyer/seller update merged into master at df9e8de (feature commit 1cdd0f3). The previous 1.1.2 APK predated those source changes, even though it remained in the download folder. Use this explicitly versioned download.

- [Latest APK](artifacts/soweto-marketplace-1.1.3-debug.apk)
- [Actual emulator screenshots](artifacts/soweto-marketplace-1.1.3-screens.zip)
- [Matching Java shared server](artifacts/soweto-java-shared-server-1.1.3.zip)
- [Build and verification metadata](artifacts/latest-apk-build.json)

The merged source updates marketplace cards, seller inventory, Market Guide, checkout/receipts, account-role handling and order flows. Two demo photos are bundled; other remote demo photos can still show placeholders. The emblem and existing colour resources were retained. Application and server source remain Java; Android layouts remain XML.

Verification on 11 November 2026: 118 Android JVM tests and 19 Java server tests passed; debug APK, lint and server distribution builds completed. A full-suite failure exposed a cached DAO in the OrderTrackingTest fixture; resetting the repository for the fresh test database resolves it without changing application behaviour.

The installed API24 APK was read back and its checksum matches the download. Upgrade preserved the existing customer account and opened the new marketplace, profile and Market Guide. This is smoke/upgrade evidence; do not treat the older 1.1.2 full device report as a new full device run for this release.

Install over the previous debug APK to preserve data when Android accepts the same signing key. Do not uninstall merely to refresh the interface, because uninstalling removes local records. Choose local demo without a server, or use the matching server for shared mode. Payments remain simulated and guidance remains rule-based.
