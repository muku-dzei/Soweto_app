# Latest APK: 1.1.5-prototype

VersionCode 7 separates public marketplace discovery from owned vendor inventory. Home and Trends browse other sellers; My Store contains only the signed-in vendor’s products. Trends shows the full available ranked feed. Games, shawarma, eggs and electronics join the local sample catalog, using bundled illustrations. Product cards show stock instead of repeated “Demo listing” labels; the sample catalog and simulated-payment notices remain.

- [Install APK](artifacts/soweto-marketplace-1.1.5-debug.apk)
- [Actual Android screenshots and verification](artifacts/soweto-marketplace-1.1.5-checks.zip)
- [Browse screenshots](images/catalog-1.1.5/README.md)
- [Public hosting instructions](PUBLIC_HOSTING.md) · [PDF](artifacts/soweto-public-hosting-guide.pdf)
- [Matching Java server](artifacts/soweto-java-shared-server-1.1.5.zip)
- [Owner and vendor account setup](OWNER_ACCESS.md)
- [Verification metadata](artifacts/latest-apk-build.json)

123 Android JVM tests and 20 server tests pass. The API24 native vendor discovery test passes six screenshot checkpoints: marketplace games, trending food/electronics, private owned shelf and publishing visibility. The packaged APK checksum matches the installed emulator APK. Independent HTTP clients and a Java 17 Docker runtime pass sharing, update, deletion and persistent-volume restart checks.

**Worldwide sharing is not deployed yet.** Follow the hosting guide to create a persistent public HTTPS server, then connect every phone to the same URL and register shared accounts. Local demo saves only on that phone. Existing local accounts/listings are not automatically uploaded. The standalone server source build passes; a full source Docker build was blocked by container DNS in this workspace and must complete on the hosting provider. Two physical phones on different networks have not been tested against a public deployment.

Install over the existing app to retain local data. The emblem and brand colors remain. There is no universal administrator password. Earlier versioned artifacts remain as historical evidence.
