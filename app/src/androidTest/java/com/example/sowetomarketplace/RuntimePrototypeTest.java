package com.example.sowetomarketplace;

import static androidx.test.espresso.Espresso.closeSoftKeyboard;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;

import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.sowetomarketplace.data.remote.RemoteConfig;

import org.hamcrest.Matcher;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Device-only evidence for the actual local prototype, using user-visible controls throughout.
 * Run each selected method with fresh app data. In particular, the walkthrough verifies the
 * first-administrator setup, which intentionally disappears after the first administrator exists.
 * No account, listing, stock, order, or review is inserted through a repository or database here.
 */
@RunWith(AndroidJUnit4.class)
public class RuntimePrototypeTest {
    // Room, password hashing, and software-emulator rendering are outside Espresso's idle tracking.
    private static final long ASYNC_TIMEOUT_MS = 180_000;
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final Bundle arguments = InstrumentationRegistry.getArguments();
    private final String serverUrl = arguments.getString("serverUrl", "").trim();
    private final String runId = String.valueOf(System.currentTimeMillis());
    private final String vendorEmail = "runtime-vendor-" + runId + "@example.invalid";
    private final String customerEmail = "runtime-customer-" + runId + "@example.invalid";
    private final String administratorEmail = "runtime-admin-" + runId + "@example.invalid";
    // Generated for this test run only; never printed or included in evidence screenshots.
    private final String fixturePassword = "Runtime!" + UUID.randomUUID();
    private final String storeName = "Runtime Store " + runId;
    private final String listingTitle = "Runtime Basket " + runId;
    private final String reviewComment = "Runtime purchase review " + runId;
    private File evidenceDirectory;
    private int stepNumber;
    private boolean credentialsVisible;
    private String activeStep = "launch";

    @Test public void vendorMarketplaceDiscoveryAndOwnedShelf() throws Exception {
        runWithEvidence(() -> {
            Intent entry=target().getPackageManager().getLaunchIntentForPackage(target().getPackageName());
            entry.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            target().startActivity(entry);
            await(withId(R.id.tvUserName));
            tap(withId(R.id.tab_profile));
            if (exists(withId(R.id.btnLogoutCustomer))) signOut(false);
            else { await(withId(R.id.btnLogoutVendor)); signOut(true); }
            register(R.id.vendorButton,vendorEmail,"Catalog Vendor","Presentation Store",false);
            await(withId(R.id.tvSectionTitle));
            onView(withId(R.id.tvSectionTitle)).check(matches(withText(containsString("Marketplace products"))));
            tap(withId(R.id.category_games));
            await(withText("Wireless Game Controller"));
            onView(withText("Wireless Game Controller")).perform(reveal());
            checkpoint("vendor_home_games_from_marketplace");
            onView(withText("Chess Board Set")).perform(reveal());
            checkpoint("chess_photo");
            tap(withId(R.id.category_all));
            tap(withId(R.id.tab_trends));
            onView(withId(R.id.tvSectionTitle)).check(matches(withText(containsString("Trending across"))));
            assertHidden(R.id.layoutSellerDashboard);
            tap(withId(R.id.category_food));
            await(withText("Chicken Shawarma Wrap"));
            onView(withText("Chicken Shawarma Wrap")).perform(reveal());
            checkpoint("trending_food_from_other_stores");
            onView(withText("Farm Eggs (tray of 30)")).perform(reveal());
            checkpoint("eggs_photo");
            tap(withId(R.id.category_electronics));
            await(withText("Android Smartphone"));
            onView(withText("Android Smartphone")).perform(reveal());
            checkpoint("trending_electronics");
            onView(withText("Everyday Laptop")).perform(reveal());
            checkpoint("laptop_photo");
            tap(withId(R.id.tab_profile));
            await(withId(R.id.btnNewListing));
            await(withText(containsString("No listings in this group")));
            assertFalse("Other merchants must not become owned inventory",exists(withText("Chicken Shawarma Wrap")));
            checkpoint("owned_shelf_excludes_other_merchants");
            tap(withId(R.id.btnNewListing));
            await(withId(R.id.textListingVisibility));
            onView(withId(R.id.textListingVisibility)).check(matches(withText(containsString("stays on this phone"))));
            checkpoint("listing_visibility_explained_before_publish");
        });
    }

    @Test public void customerProfileNightModeContrast() throws Exception {
        runWithEvidence(() -> {
            Intent launch=target().getPackageManager().getLaunchIntentForPackage(target().getPackageName());
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            target().startActivity(launch);
            await(withId(R.id.tvUserName));
            Intent profile=new Intent(target(), ProfileActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            target().startActivity(profile);
            await(withId(R.id.textFavoriteCount));
            int original=androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode();
            try {
                instrumentation.runOnMainSync(() -> androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES));
                await(withId(R.id.textFavoriteCount));
                for(int id:new int[]{R.id.textFavoriteCount,R.id.textAddress,R.id.textOrderCount}) {
                    onView(withId(id)).check((view,missing) -> {
                        if(missing!=null)throw missing;
                        android.widget.TextView text=(android.widget.TextView)view;
                        android.view.ViewParent parent=text.getParent();
                        while(!(parent instanceof com.google.android.material.card.MaterialCardView))parent=parent.getParent();
                        int background=((com.google.android.material.card.MaterialCardView)parent).getCardBackgroundColor().getDefaultColor();
                        assertTrue("Customer summary requires readable night-mode contrast",androidx.core.graphics.ColorUtils.calculateContrast(text.getCurrentTextColor(),background)>=4.5);
                    });
                }
                checkpoint("customer_profile_readable_in_night_mode");
            } finally {
                int restore=original==-100?androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM:original;
                instrumentation.runOnMainSync(() -> androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(restore));
            }
        });
    }

    @Test public void ownerEntryRequiresAdministratorLogin() throws Exception {
        runWithEvidence(() -> {
            target().startActivity(new Intent(target(),RoleSelectionActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            await(withId(R.id.customerButton));
            assertFalse("No public administrator button",exists(withText("Market administrator")));
            checkpoint("welcome_without_public_admin_button");
            openRole(R.id.roleEmblem);
            await(withId(R.id.etPassword));
            await(allOf(withId(R.id.tvRoleHeader),withText(containsString("Administrator"))));
            assertFalse("Owner gesture must not grant admin privileges",com.example.sowetomarketplace.data.model.UserSession.get().isAdmin());
            checkpoint("owner_entry_requires_credentials");
        });
    }

    @Test public void passwordHashingWorksOnMinimumAndroid() {
        com.example.sowetomarketplace.auth.PasswordHasher hasher = new com.example.sowetomarketplace.auth.PasswordHasher();
        String secret = "RuntimeOnly-" + UUID.randomUUID();
        com.example.sowetomarketplace.auth.PasswordHasher.Hash hash = hasher.create(secret);
        assertTrue(hasher.verify(secret, hash.saltBase64, hash.hashBase64));
        assertFalse(hasher.verify("incorrect", hash.saltBase64, hash.hashBase64));
        // Independently calculated UTF-8 PBKDF2 vector verifies existing native-provider hashes.
        assertTrue(hasher.verify("Pässwörd 🔒", "MDEyMzQ1Njc4OWFiY2RlZg==",
                "uUGJ4Oj+0RnQHRIUSVQggNrXfyPKaQSSBSK5HDc08x4="));
    }

    @Test public void launchSmoke() throws Exception {
        runWithEvidence(() -> {
            launchFreshEntry();
            await(withId(R.id.customerButton));
            await(withId(R.id.vendorButton));
            await(withId(R.id.roleEmblem));
            checkpoint("launch_role_selection");
            tap(withId(R.id.vendorButton));
            await(allOf(withId(R.id.tvRoleHeader), withText("Vendor Sign In")));
            checkpoint("vendor_login_empty_fields");
            pressBack();
            tap(withId(R.id.customerButton));
            await(allOf(withId(R.id.tvRoleHeader), withText("Customer Sign In")));
            checkpoint("customer_login_empty_fields");
        });
    }

    @Test public void localMarketplaceWalkthrough() throws Exception {
        runWithEvidence(() -> {
            launchFreshEntry();
            if (!serverUrl.isEmpty()) {
                activeStep = "select_shared_market";
                tap(withId(R.id.connectionButton));
                type(R.id.editServerAddress, serverUrl);
                tap(withId(R.id.buttonConnectMarket));
                await(withId(R.id.customerButton));
                assertTrue("The connection screen should select the shared server", RemoteConfig.enabled());
            } else assertFalse("This walkthrough requires the local demo selected in Connection settings", RemoteConfig.enabled());
            await(withId(R.id.vendorButton));
            checkpoint(serverUrl.isEmpty() ? "local_role_selection" : "shared_market_role_selection");

            register(R.id.vendorButton, vendorEmail, "Runtime Vendor", storeName, false);
            await(allOf(withId(R.id.tvUserBadge), withText("SELLER")));
            checkpoint("vendor_registered");
            tap(withId(R.id.btnAddListing));
            await(withId(R.id.editListingTitle));
            type(R.id.editListingTitle, listingTitle);
            type(R.id.editListingDescription, "Handwoven basket for an ephemeral local runtime purchase.");
            type(R.id.editListingCategory, "Home & Decor");
            type(R.id.editListingPrice, "45.50");
            type(R.id.editListingStock, "4");
            type(R.id.editListingLocation, "Runtime pickup stall, Soweto Market");
            type(R.id.editListingOpeningHour, "0");
            type(R.id.editListingClosingHour, "24");
            checkpoint("listing_form_complete");
            tap(withId(R.id.buttonSaveDraft));
            await(withId(R.id.bottomNav));
            tap(withId(R.id.tab_profile));
            await(withId(R.id.vendorListingContainer));
            tap(withId(R.id.segDrafts));
            await(withText(containsString(listingTitle + "\n")));
            await(withText("Resume draft"));
            checkpoint("saved_draft_on_vendor_shelf");
            tap(withText("Resume draft"));
            await(allOf(withId(R.id.editListingTitle), withText(listingTitle)));
            onView(withId(R.id.editListingPrice)).check(matches(withText("45.50")));
            onView(withId(R.id.editListingStock)).check(matches(withText("4")));
            checkpoint("draft_resumed_with_saved_fields");
            tap(withId(R.id.buttonPublishListing));
            await(withId(R.id.vendorListingContainer));
            tap(withId(R.id.segAll));
            await(withText("Edit listing"));
            checkpoint("listing_published");

            tap(withText("Edit listing"));
            await(allOf(withId(R.id.editListingTitle), withText(listingTitle)));
            type(R.id.editListingDescription, "Edited basket description retained through the real listing editor.");
            tap(withId(R.id.buttonPublishListing));
            await(withId(R.id.vendorListingContainer));
            tap(withText("Adjust stock"));
            await(withText("Stock for " + listingTitle));
            onView(isAssignableFrom(EditText.class)).perform(replaceText("2"));
            closeSoftKeyboard();
            tap(withText("Save stock"));
            await(withText(containsString("LOW_STOCK  ·  2 in stock")));
            checkpoint("edited_listing_and_low_stock");
            tap(withId(R.id.btnVendorInsights));
            await(allOf(withId(R.id.insightsSummary), withText(containsString("0 completed order items"))));
            onView(withId(R.id.insightsSummary)).check(matches(withText(containsString("Completed sales revenue: ZMW 0.00"))));
            onView(withId(R.id.insightsSummary)).check(matches(withText(containsString("Insufficient history for a demand projection."))));
            checkpoint("vendor_insights_requires_completed_sales_history");
            tap(withId(R.id.insightsBack));
            await(withId(R.id.btnLogoutVendor));
            signOut(true);

            register(R.id.customerButton, customerEmail, "Runtime Customer", null, false);
            await(allOf(withId(R.id.tvUserBadge), withText("CUSTOMER")));
            checkpoint("customer_registered");
            assertHidden(R.id.layoutSellerDashboard);
            assertHidden(R.id.btnAddListing);
            assertHidden(R.id.tab_sell);
            checkpoint("customer_seller_controls_hidden");
            tap(withId(R.id.tab_ask));
            await(withId(R.id.guideQuery));
            // The numeric suffix identifies the fixture, but a bare number requests clarification.
            type(R.id.guideQuery, "Runtime Basket");
            type(R.id.guideBudget, "46.00");
            tap(withId(R.id.guideCompare));
            await(allOf(withId(R.id.guideMessage), withText(containsString("Rule-based comparison of listed prices."))));
            await(withText(allOf(containsString(storeName), containsString("Total ZMW 45.50"), containsString("Stock: 2 piece"))));
            await(withText("View " + listingTitle));
            onView(withText("View " + listingTitle)).perform(reveal());
            checkpoint("market_guide_finds_real_listing_with_budget");
            tap(withText("View " + listingTitle));
            await(allOf(withId(R.id.textDetailTitle), withText(listingTitle)));
            checkpoint("market_guide_opens_matching_product");
            tap(withId(R.id.buttonDetailBack));
            await(withId(R.id.guideBack));
            tap(withId(R.id.guideBack));
            await(withId(R.id.bottomNav));
            type(R.id.etSearchBox, listingTitle);
            await(allOf(withId(R.id.titleText), withText(listingTitle)));
            tap(allOf(withId(R.id.titleText), withText(listingTitle)));
            await(allOf(withId(R.id.textDetailTitle), withText(listingTitle)));
            await(allOf(withId(R.id.textDetailDescription), withText("Edited basket description retained through the real listing editor.")));
            await(allOf(withId(R.id.buttonDetailAddToCart), isEnabled()));
            checkpoint("customer_browses_published_listing");
            tap(withId(R.id.buttonDetailAddToCart));
            tap(withId(R.id.buttonDetailCart));
            await(allOf(withId(R.id.tvCartItemCountHeader), withText("1 Item Selected")));
            checkpoint("customer_cart_contains_listing");
            tap(withId(R.id.btnCheckout));
            await(withId(R.id.radioPickup));
            tap(withId(R.id.radioPickup));
            tap(withId(R.id.radioReviewCash));
            type(R.id.editSellerNotes, "Runtime pickup; no real payment or delivery.");
            onView(withId(R.id.textReviewTotal)).check(matches(withText("Total  ZMW 45.50")));
            onView(withId(R.id.textDemoNotice)).perform(reveal());
            checkpoint("pickup_checkout_review");
            tap(withId(R.id.btnPlaceDemoOrder));
            await(withText("Demo order placed"));
            checkpoint("simulated_order_placed");
            tap(withText("Done"));
            await(withId(R.id.btnBack));
            tap(withId(R.id.btnBack));
            await(withId(R.id.buttonDetailBack));
            tap(withId(R.id.buttonDetailBack));
            await(withId(R.id.bottomNav));
            tap(withId(R.id.tab_profile));
            await(withId(R.id.textOrderCount));
            assertHidden(R.id.vendorListingContainer);
            assertHidden(R.id.btnNewListing);
            assertHidden(R.id.btnVendorOrders);
            checkpoint("customer_profile_has_no_vendor_shelf");
            tap(withId(R.id.textOrderCount));
            await(withText(containsString(listingTitle + " × 1")));
            checkpoint("customer_tracks_placed_order");
            tap(withText("Back"));
            await(withId(R.id.btnLogoutCustomer));
            signOut(false);

            signIn(R.id.vendorButton, vendorEmail);
            tap(withId(R.id.tab_profile));
            await(withId(R.id.btnVendorOrders));
            tap(withId(R.id.btnVendorOrders));
            await(withText("Customer orders"));
            await(withText(containsString(listingTitle + " × 1")));
            await(withText(containsString("Fulfillment: pickup")));
            checkpoint("vendor_receives_pickup_order");
            tap(withText("Mark accepted"));
            await(withText("Mark ready"));
            checkpoint("vendor_accepts_order");
            tap(withText("Mark ready"));
            await(withText("Mark completed"));
            checkpoint("vendor_marks_order_ready");
            tap(withText("Mark completed"));
            await(withText(containsString(" · completed\n")));
            checkpoint("vendor_completes_order");
            tap(withText("Back"));
            await(withId(R.id.btnLogoutVendor));
            tap(withId(R.id.btnVendorInsights));
            await(allOf(withId(R.id.insightsSummary), withText(containsString("1 completed order items"))));
            onView(withId(R.id.insightsSummary)).check(matches(withText(containsString("Completed sales revenue: ZMW 45.50"))));
            onView(withId(R.id.insightsSummary)).check(matches(withText(containsString("Insufficient history for a demand projection."))));
            await(withText(allOf(containsString(listingTitle), containsString("Insufficient product history for a projection or stock cover estimate."))));
            checkpoint("vendor_insights_records_sale_without_inventing_projection");
            tap(withId(R.id.insightsBack));
            await(withId(R.id.btnLogoutVendor));
            signOut(true);

            signIn(R.id.customerButton, customerEmail);
            tap(withId(R.id.tab_profile));
            await(withId(R.id.textOrderCount));
            tap(withId(R.id.textOrderCount));
            await(withText("Leave a review"));
            checkpoint("customer_sees_completed_purchase");
            tap(withText("Leave a review"));
            await(withHint("Your review"));
            onView(withHint("Your review")).perform(replaceText(reviewComment));
            closeSoftKeyboard();
            tap(withText("Submit review"));
            awaitAbsent(withHint("Your review"));
            tap(withText("View product"));
            await(allOf(withId(R.id.textDetailTitle), withText(listingTitle)));
            await(withText(containsString(reviewComment)));
            await(allOf(withId(R.id.textDetailRating), withText("5.0 / 5 · 1 review")));
            checkpoint("completed_purchase_review_visible");
            tap(withId(R.id.buttonDetailBack));
            await(withText("My orders"));
            tap(withText("Back"));
            await(withId(R.id.btnLogoutCustomer));
            signOut(false);

            if (serverUrl.isEmpty()) register(R.id.roleEmblem, administratorEmail, "Runtime Administrator", null, true);
            else {
                String email = arguments.getString("adminEmail", "");
                String password = arguments.getString("adminPassword", "");
                assertFalse("Pass the temporary server administrator's adminEmail argument", email.isEmpty());
                assertFalse("Pass the temporary server administrator's adminPassword argument", password.isEmpty());
                signIn(R.id.roleEmblem, email, password, R.id.textAdminSummary);
            }
            await(withId(R.id.textAdminSummary));
            await(withText(containsString(storeName + " · Not verified")));
            checkpoint(serverUrl.isEmpty() ? "first_local_administrator_created" : "shared_administrator_signed_in");
            tap(withText("Verify vendor"));
            await(withText(containsString(storeName + " · Verified")));
            checkpoint("administrator_verifies_vendor");
            String categoryName = "Runtime Category " + runId;
            type(R.id.editAdminCategory, categoryName);
            tap(withId(R.id.buttonAdminAddCategory));
            await(withText(categoryName + " · Remove"));
            checkpoint("administrator_adds_category");
            tap(withText(categoryName + " · Remove"));
            await(withText("Remove " + categoryName + "?"));
            tap(withText("Remove"));
            awaitAbsent(withText(categoryName + " · Remove"));
            checkpoint("administrator_removes_category");
        });
    }

    /** Optional external-activity coverage. It does not depend on a seeded image or camera app. */
    @Test public void photoPickerCancellationPreservesListing() throws Exception {
        runWithEvidence(() -> {
            launchFreshEntry();
            register(R.id.vendorButton, vendorEmail, "Runtime Photo Vendor", storeName, false);
            tap(withId(R.id.btnAddListing));
            type(R.id.editListingTitle, listingTitle);
            tap(withId(R.id.buttonChoosePhoto));
            long deadline = SystemClock.uptimeMillis() + ASYNC_TIMEOUT_MS;
            boolean externalActivity = false;
            while (SystemClock.uptimeMillis() < deadline) {
                AccessibilityNodeInfo root = instrumentation.getUiAutomation().getRootInActiveWindow();
                if (root != null) {
                    CharSequence packageName = root.getPackageName();
                    externalActivity = packageName != null && !target().getPackageName().contentEquals(packageName);
                    root.recycle();
                    if (externalActivity) break;
                }
                SystemClock.sleep(300);
            }
            assertTrue("Gallery chooser should open an external system activity", externalActivity);
            checkpoint("gallery_picker_open");
            injectBack();
            // Some images expose a resolver followed by DocumentsUI; cancel any remaining layer.
            for (int attempt = 0; attempt < 3 && !exists(withId(R.id.editListingTitle)); attempt++) {
                SystemClock.sleep(500);
                injectBack();
            }
            await(allOf(withId(R.id.editListingTitle), withText(listingTitle)));
            checkpoint("gallery_cancel_preserves_listing_title");
        });
    }

    private void launchFreshEntry() {
        Intent launch = target().getPackageManager().getLaunchIntentForPackage(target().getPackageName());
        assertNotNull("Launcher activity must be installed", launch);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        target().startActivity(launch);
        await(withId(R.id.customerButton));
    }

    private void register(int roleButton, String email, String name, String store, boolean administrator) {
        activeStep = administrator ? "administrator_registration" : store == null ? "customer_registration" : "vendor_registration";
        openRole(roleButton);
        await(withId(R.id.etEmail));
        if (administrator) await(allOf(withId(R.id.btnSignIn), withText("Set up local administrator")));
        else tap(withId(R.id.tvSignUp));
        await(withId(R.id.etDisplayName));
        credentialsVisible = true;
        type(R.id.etDisplayName, name);
        type(R.id.etEmail, email);
        type(R.id.etPassword, fixturePassword);
        if (store != null) type(R.id.etExtraField, store);
        tap(withId(R.id.btnSignIn));
        awaitAuthentication(administrator ? R.id.textAdminSummary : R.id.bottomNav);
        credentialsVisible = false;
    }

    private void signIn(int roleButton, String email) {
        signIn(roleButton, email, fixturePassword, R.id.bottomNav);
    }

    private void signIn(int roleButton, String email, String password, int destinationId) {
        activeStep = "returning_account_sign_in";
        openRole(roleButton);
        await(withId(R.id.etEmail));
        credentialsVisible = true;
        type(R.id.etEmail, email);
        type(R.id.etPassword, password);
        tap(withId(R.id.btnSignIn));
        awaitAuthentication(destinationId);
        credentialsVisible = false;
    }

    private void awaitAuthentication(int destinationId) {
        long deadline = SystemClock.uptimeMillis() + ASYNC_TIMEOUT_MS;
        String[] errors = {"Unable to create account", "Unable to create administrator",
                "Email or password is incorrect", "An account already uses this email",
                "An administrator already exists. Sign in with that account."};
        while (SystemClock.uptimeMillis() < deadline) {
            if (exists(withId(destinationId))) return;
            for (String error : errors) {
                assertFalse("Authentication screen reported: " + error, exists(withText(error)));
            }
            SystemClock.sleep(300);
        }
        await(withId(destinationId));
    }

    private void signOut(boolean vendor) throws Exception {
        tap(withId(vendor ? R.id.btnLogoutVendor : R.id.btnLogoutCustomer));
        await(withText("Sign out?"));
        tap(withId(android.R.id.button1));
        await(withId(R.id.customerButton));
        checkpoint(vendor ? "vendor_signed_out" : "customer_signed_out");
    }

    private void type(int id, String value) {
        await(withId(id));
        onView(withId(id)).perform(reveal(), replaceText(value));
        closeSoftKeyboard();
    }

    private void assertHidden(int id) {
        onView(withId(id)).check((view, missing) -> {
            if (missing == null) assertFalse("Vendor control should be hidden for a customer", view.isShown());
        });
    }

    private void openRole(int roleButton) {
        if (roleButton == R.id.roleEmblem) {
            await(withId(roleButton));
            onView(withId(roleButton)).perform(longClick());
        } else tap(withId(roleButton));
    }

    private void tap(Matcher<View> matcher) {
        await(matcher);
        closeSoftKeyboard();
        onView(matcher).perform(reveal(), click());
    }

    /** Request the normal parent scrolling behavior, then let Espresso inject the actual action. */
    private ViewAction reveal() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isAssignableFrom(View.class); }
            @Override public String getDescription() { return "scroll the real parent to reveal this control"; }
            @Override public void perform(UiController ui, View view) {
                // Nested vertical + horizontal scrolling needs both parents revealed.
                android.view.ViewParent parent=view.getParent();
                while(parent!=null) {
                    if(parent instanceof android.widget.HorizontalScrollView) {
                        android.widget.HorizontalScrollView scroll=(android.widget.HorizontalScrollView)parent;
                        Rect bounds=new Rect(0,0,view.getWidth(),view.getHeight());
                        scroll.offsetDescendantRectToMyCoords(view,bounds);
                        scroll.scrollTo(Math.max(0,scroll.getScrollX()+bounds.left-scroll.getPaddingLeft()),scroll.getScrollY());
                    }
                    parent=parent.getParent();
                }
                view.requestRectangleOnScreen(new Rect(0, 0, view.getWidth(), view.getHeight()), true);
                ui.loopMainThreadUntilIdle();
                ui.loopMainThreadForAtLeast(150);
            }
        };
    }

    private boolean exists(Matcher<View> matcher) {
        try {
            onView(allOf(matcher, withEffectiveVisibility(Visibility.VISIBLE)))
                    .check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            return true;
        } catch (NoMatchingViewException | AssertionError missing) {
            return false;
        }
    }

    private void await(Matcher<View> matcher) {
        long deadline = SystemClock.uptimeMillis() + ASYNC_TIMEOUT_MS;
        while (SystemClock.uptimeMillis() < deadline) {
            if (exists(matcher)) return;
            SystemClock.sleep(300);
        }
        // Report the actual Espresso mismatch only after giving the untracked executors time.
        onView(matcher).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
    }

    private void awaitAbsent(Matcher<View> matcher) {
        long deadline = SystemClock.uptimeMillis() + ASYNC_TIMEOUT_MS;
        while (SystemClock.uptimeMillis() < deadline) {
            if (!exists(matcher)) return;
            SystemClock.sleep(300);
        }
        assertFalse("Control should disappear after the asynchronous action", exists(matcher));
    }

    private void injectBack() {
        long now = SystemClock.uptimeMillis();
        instrumentation.getUiAutomation().injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0), true);
        instrumentation.getUiAutomation().injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0), true);
    }

    private Context target() { return instrumentation.getTargetContext(); }

    private void checkpoint(String name) throws Exception {
        activeStep = name;
        writeEvidence(name, "passed", true, "");
    }

    private void writeEvidence(String name, String status, boolean screenshot, String failureType) throws Exception {
        if (evidenceDirectory == null) {
            File base = target().getExternalFilesDir(null);
            if (base == null) base = target().getFilesDir();
            evidenceDirectory = new File(base, "runtime-evidence/" + runId);
            assertTrue("Evidence directory should be writable", evidenceDirectory.isDirectory() || evidenceDirectory.mkdirs());
        }
        String stem = String.format(java.util.Locale.ROOT, "%02d_%s", ++stepNumber, name);
        JSONObject record = new JSONObject();
        record.put("run_id", runId);
        record.put("step", name);
        record.put("status", status);
        record.put("mode", serverUrl.isEmpty() ? "local_demo" : "shared_market");
        record.put("elapsed_realtime_ms", SystemClock.elapsedRealtime());
        if (!failureType.isEmpty()) record.put("failure_type", failureType);
        if (screenshot && !credentialsVisible) {
            instrumentation.waitForIdleSync();
            Bitmap bitmap = instrumentation.getUiAutomation().takeScreenshot();
            assertNotNull("The device should provide a screenshot", bitmap);
            File png = new File(evidenceDirectory, stem + ".png");
            try (FileOutputStream output = new FileOutputStream(png)) {
                assertTrue("Screenshot should encode as PNG", bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
            } finally { bitmap.recycle(); }
            record.put("screenshot", png.getAbsolutePath());
        } else record.put("screenshot_omitted", "credential_entry");
        File json = new File(evidenceDirectory, stem + ".json");
        try (FileOutputStream output = new FileOutputStream(json)) {
            output.write(record.toString(2).getBytes(StandardCharsets.UTF_8));
        }
        Bundle progress = new Bundle();
        progress.putString("stream", "RUNTIME_STEP " + record + "\n");
        instrumentation.sendStatus(0, progress);
    }

    private void runWithEvidence(ThrowingAction action) throws Exception {
        try { action.run(); }
        catch (Throwable failure) {
            try { writeEvidence(activeStep, "failed", true, failure.getClass().getSimpleName()); }
            catch (Exception evidenceFailure) { failure.addSuppressed(evidenceFailure); }
            if (failure instanceof Exception) throw (Exception) failure;
            if (failure instanceof Error) throw (Error) failure;
            throw new RuntimeException(failure);
        }
    }

    private interface ThrowingAction { void run() throws Exception; }
}
