# Let phones on different networks share products

## What is ready, and what is not

The Android app and Java API support shared catalog records. A vendor publication is visible to another connected customer after refresh. Automated independent-client checks and a Java 17 container runtime check cover publishing, editing, deletion and persistence after restart. A public service has NOT been deployed by this repository update; there is no working public URL until you create one with a hosting provider.

Local demo is separate: it stores records on that phone. Its sample catalog is not a public live market. Moving to a shared server does not upload old local accounts or listings automatically.

## Recommended beginner route: Render Docker service

The repository supplies `Dockerfile`, `render.yaml` and `deployment/server-settings.gradle.kts`. The build includes only the Java server, without the Android SDK. Render is one possible provider; you choose and control the account.

**Storage and cost:** the blueprint selects a Starter web service with a 1 GB persistent disk mounted at `/data`. Persistent disks require a paid plan. Check current provider pricing before creating the service. Do not rely on an ephemeral free filesystem to retain the SQLite database through deployments.

1. Create/sign into your Render account at https://render.com and connect your GitHub account.
2. In the dashboard choose **New → Blueprint** and select `muku-dzei/Soweto_app`, branch `master`. Use the root `render.yaml`. If the labels differ, create a Docker Web Service from that repository and apply the settings below manually.
3. Review the plan, region and persistent disk before approving creation. Keep a single service instance for this SQLite-backed prototype.
4. Set these runtime environment variables in the provider dashboard:

| Variable | Value |
|---|---|
| MARKET_HOST | `0.0.0.0` |
| MARKET_PORT | `10000` |
| MARKET_DB | `/data/marketplace.sqlite` |
| MARKET_ADMIN_EMAIL | Your chosen shared-market administrator email |
| MARKET_ADMIN_PASSWORD | Your own strong, private initial administrator password |

Never commit the password to GitHub or paste it into a public message. The server creates the configured administrator if absent; it does not reset an existing administrator's password on restart. Your phone's local-demo admin account is NOT automatically the shared-server administrator.

5. Deploy the service. The image builds with Gradle/JDK 25 and runs Java 17 server classes. No Android build or SDK installation is needed on the provider.
6. Wait for the service to be healthy. The configured health check is `/health`.
7. Copy the actual HTTPS address supplied by the provider. For example, `https://YOUR-SERVICE.onrender.com` is a placeholder, not an address already created for you.
8. Open `https://YOUR-ACTUAL-SERVICE/health` in a browser. It should return a successful JSON health response. Keep the persistent disk and database path unchanged when redeploying. Arrange consistent database backups; copying a live SQLite main file alone can omit WAL data.

## Set up both phones

On EACH phone:

1. Install the latest APK over the existing app to retain local records.
2. Sign out to reach the welcome screen.
3. Choose **Choose local or shared market**.
4. Enter the SAME actual public HTTPS service origin and press **Connect to shared market**. Do not enter the example placeholder literally.
5. Register/sign in on that shared market: Vendor on phone A, Customer on phone B. Existing local-demo credentials do not imply that an account exists on the server.

Do not use `localhost`, `127.0.0.1`, `10.0.2.2` or a private Wi-Fi address for phones on unrelated networks. Those addresses are not your public hosted service. Nonlocal connections require HTTPS.

## Prove that sharing works

1. On phone A, create an OWNED vendor listing with title, price, stock greater than zero, valid hours and supported fulfilment. Add a retained JPEG/PNG/WebP photo if needed; server uploads are limited to 2 MiB.
2. Press **Publish to shared market**, not Save draft. The listing form states where the product will be stored.
3. On phone B, return to Home or reopen the app to refresh, then search for the exact title. Check the seller name and price.
4. Edit stock on phone A. Refresh phone B and confirm the change.
5. Optional: place a simulated order on phone B and fulfil the purchased item on A. Payment remains simulated, even though the shared order record is saved.
6. Restart/redeploy the service with the SAME persistent disk and confirm products/orders remain.

A saved draft remains private to its owner. My Store contains only that vendor's owned inventory. Home and Trends browse the public published catalog; seeing another seller's product there does not make it yours.

## Administrator sign-in

Connect the phone to the shared HTTPS market first. On the welcome screen long-press the orange emblem, then sign in with the administrator email/password configured for the SERVER. Public customer/vendor registration cannot create a server administrator. Local first-admin setup remains separate and controls only that phone's local database.

## If products are not appearing on another phone

- Confirm both phones show the same server origin, not Local mode.
- Confirm the public `/health` URL works from mobile data as well as Wi-Fi.
- Verify the product was published, has positive stock and matches the current search/category filters.
- Refresh the customer screen. Current updates are request-based, not push notifications.
- Check deployment logs and that the database file is on the persistent disk.
- If a phone reports a TLS error, fix the service certificate/HTTPS configuration; do not bypass certificate verification.

## Verification boundaries

The server-only Gradle build passes independently of the Android project. The Java 17 runtime image was built and exercised with independent vendor/customer clients and a persistent Docker volume. A full source Docker build in the cloud workspace was blocked by container DNS resolution of `services.gradle.org`; that build stage must complete on your hosting provider. No claim is made here that two physical phones on unrelated networks were tested against a public deployment.

This is an academic prototype: real payments, production operations and broad physical-device evaluation remain separate work. The new stock-card wording does not turn sample catalog records into verified real-world seller stock.
