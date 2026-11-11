# Latest APK: 1.1.6-prototype

VersionCode 8 replaces the seven bundled product illustrations with the exact photos uploaded by the user. Stable drawable names preserve existing local catalog references without database changes; vendor-uploaded photos are not overridden. The emblem and colors remain unchanged.

Version 1.1.5 separated public marketplace discovery from owned vendor inventory. Home and Trends browse other sellers; My Store contains only the signed-in vendor’s products. Trends shows the full available ranked feed. Games, shawarma, eggs and electronics join the local sample catalog, now using the uploaded photos. Product cards show stock instead of repeated “Demo listing” labels; the sample catalog and simulated-payment notices remain.

- [Install APK](artifacts/soweto-marketplace-1.1.6-debug.apk)
- [Actual Android screenshots and verification](artifacts/soweto-marketplace-1.1.6-checks.zip)
- [Browse screenshots](images/catalog-1.1.6/README.md)
- [Public hosting instructions](PUBLIC_HOSTING.md) · [PDF](artifacts/soweto-public-hosting-guide.pdf)
- [Matching Java server](artifacts/soweto-java-shared-server-1.1.5.zip)
- [Owner and vendor account setup](OWNER_ACCESS.md)
- [Verification metadata](artifacts/latest-apk-build.json)

123 Android JVM tests, the debug build and lint pass. One API24 native vendor-flow test passes nine screenshot checkpoints; all seven photos were visually inspected. The downloadable APK checksum matches the installed emulator APK. Verification details are recorded in the linked build metadata. The server is unchanged from 1.1.5; its earlier 20 HTTP tests and Java 17 container checks remain historical evidence, not a new public deployment test.

**Worldwide sharing is not deployed yet.** Follow the hosting guide to create a persistent public HTTPS server, then connect every phone to the same URL and register shared accounts. Local demo saves only on that phone. Existing local accounts/listings are not automatically uploaded. The standalone server source build passes; a full source Docker build was blocked by container DNS in this workspace and must complete on the hosting provider. Two physical phones on different networks have not been tested against a public deployment.

Install over the existing app to retain local data. The emblem and brand colors remain. There is no universal administrator password. Earlier versioned artifacts remain as historical evidence.
