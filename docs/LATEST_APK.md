# Latest APK: 1.1.4-prototype

VersionCode 6 fixes the customer-profile night-mode panel and removes the public administrator button. Owner access uses a long-press on the welcome emblem followed by actual administrator authentication.

- [Latest APK](artifacts/soweto-marketplace-1.1.4-debug.apk)
- [Owner and vendor account setup](OWNER_ACCESS.md)
- [Actual screenshots and checks](artifacts/soweto-marketplace-1.1.4-checks.zip)
- [Verification metadata](artifacts/latest-apk-build.json)

120 Android JVM tests and 19 server tests pass. Two selected API24 device tests pass for night-mode profile readability and owner-entry authentication. The downloaded APK checksum matches the installed APK. These are focused device checks; they do not claim a new full shared-market walkthrough. The Java server from 1.1.3 remains unchanged/compatible.

Install over the existing app to retain local data. Your local-phone accounts must be created on that phone; there is no shipped universal owner password. See the setup guide before signing in. Existing versioned artifacts and historical reports remain available.
