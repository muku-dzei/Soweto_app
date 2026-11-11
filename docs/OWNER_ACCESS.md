# Owner access and local logins — 1.1.4

Install the update over your current APK to retain local accounts. In local demo, your phone owns its database: accounts created in a cloud emulator or another phone are not logins for your phone. No default admin or vendor password is shipped, and existing password hashes cannot be retrieved as plaintext.

## Restore the welcome screen

If you are already signed in, open Profile and choose Sign out. The app deliberately restores your current account on normal launch, so it does not show role selection on every launch.

## Administrator: create your owner login once

1. From the welcome screen, long-press the top orange emblem. The public Market administrator button has been removed.
2. On a local database with no administrator, choose your name, an email identifier and a strong private password, then Set up local administrator.
3. A suggested distinct email identifier is `leolyn.admin@soweto.local`; it is not a pre-created account. Enter it during setup if you want to use it. Local demo does not send an email verification message.
4. On later visits use the SAME email and password in Administrator Sign In. If the screen already says Sign In rather than first setup, an administrator already exists: use the credentials previously created on that phone.

Long-press is a navigation shortcut, not the security boundary. Administrator credentials and role checks still protect the dashboard. Local admin manages only this phone's local demo, not another phone's private database. Shared-market admins are still configured by the server operator.

## Vendor: create the login for sales insights

1. Choose Continue as vendor, then Create Account; alternatively use Open a vendor account from the customer profile.
2. Create your store with your chosen email/password. Suggested distinct email: `leolyn.vendor@soweto.local` (register it first; it is not shipped/pre-created).
3. Sign in as Vendor, open My Store, then Sales and stock insights.
4. New stores show zero completed sales and insufficient history. Complete an order's owned item through Accepted, Ready and Completed to populate real sales. A projection needs at least three distinct eligible order dates in the last seven days; purchases all on one date do not meet that requirement.

Vendor sales insights and the administrator dashboard are separate. Admin status does not automatically turn an account into a vendor account. The existing customer account remains available under Continue as customer.

## Profile repair

The blank green panel was a night-theme background/text contrast conflict. The summary now keeps its readable card surface while showing favourites, delivery address and orders. The logo, colour resource values and existing records are preserved. Night-mode contrast regression and emulator checks pass; the physical Samsung screenshot device was not directly connected.

For cross-phone use on different networks, follow [Public hosting and phone setup](PUBLIC_HOSTING.md). Local owner/vendor logins do not automatically exist on that server.
