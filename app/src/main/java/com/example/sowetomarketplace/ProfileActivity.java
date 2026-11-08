package com.example.sowetomarketplace;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Button;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.sowetomarketplace.auth.RoleContract;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.CustomerRepository;
import com.example.sowetomarketplace.data.repo.DemoOrderRepository;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.example.sowetomarketplace.ui.listing.NewListingActivity;
import java.util.ArrayList;
import java.util.List;

public class ProfileActivity extends AppCompatActivity {
    private List<Product> sellerListings = new ArrayList<>();
    private LinearLayout listingContainer;
    private TextView summary;
    private String selectedStatus;
    private String profileAccountId;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!UserSession.get().isAuthenticated()) {
            startActivity(new Intent(this, RoleSelectionActivity.class)); finish(); return;
        }
        if (!UserSession.get().isSeller() && !UserSession.get().isCustomer()) { finish(); return; }
        profileAccountId = UserSession.get().getAccountId();
        if (UserSession.get().isSeller()) setupVendor(); else setupCustomer();
    }

    private void setupCustomer() {
        setContentView(R.layout.activity_customer_profile);
        ((TextView)findViewById(R.id.textCustomerName)).setText(UserSession.get().getUserName());
        String accountId = UserSession.get().getAccountId();
        CustomerRepository customers = CustomerRepository.get(this);
        customers.favorites(accountId).observe(this, values -> ((TextView)findViewById(R.id.textFavoriteCount)).setText("♡  " + (values == null ? 0 : values.size()) + " saved favourites"));
        customers.address(accountId).observe(this, value -> ((TextView)findViewById(R.id.textAddress)).setText(value == null ? "⌂  Add delivery address" : "⌂  " + value.addressLine));
        DemoOrderRepository.get(this).orders(accountId).observe(this, values -> ((TextView)findViewById(R.id.textOrderCount)).setText("▤  " + (values == null ? 0 : values.size()) + " orders · tap to track"));
        findViewById(R.id.textOrderCount).setOnClickListener(v -> startActivity(new Intent(this, com.example.sowetomarketplace.ui.orders.OrderHistoryActivity.class)));
        findViewById(R.id.textAddress).setOnClickListener(v -> editAddress(customers, accountId));
        findViewById(R.id.btnOpenVendorAccount).setOnClickListener(v -> {
            Intent intent = new Intent(this, com.example.sowetomarketplace.ui.login.LoginActivity.class);
            RoleContract.putRole(intent, UserSession.UserRole.SELLER); startActivity(intent);
        });
        findViewById(R.id.btnLogoutCustomer).setOnClickListener(v -> confirmSignOut());
    }

    private void setupVendor() {
        setContentView(R.layout.activity_profile);
        ((TextView)findViewById(R.id.textStoreName)).setText(UserSession.get().getStoreName());
        listingContainer = findViewById(R.id.vendorListingContainer);
        summary = findViewById(R.id.textShelfSummary);
        findViewById(R.id.btnNewListing).setOnClickListener(v -> startActivity(new Intent(this, NewListingActivity.class)));
        findViewById(R.id.btnVendorInsights).setOnClickListener(v -> startActivity(new Intent(this, com.example.sowetomarketplace.ui.insights.MarketInsightsActivity.class)));
        findViewById(R.id.btnVendorOrders).setOnClickListener(v -> startActivity(new Intent(this, com.example.sowetomarketplace.ui.orders.OrderHistoryActivity.class)));
        findViewById(R.id.segAll).setOnClickListener(v -> renderListings(null));
        findViewById(R.id.segToday).setOnClickListener(v -> renderListings("LOW_STOCK"));
        findViewById(R.id.segDrafts).setOnClickListener(v -> renderListings("DRAFT"));
        findViewById(R.id.segPaused).setOnClickListener(v -> renderListings("PAUSED"));
        findViewById(R.id.btnLogoutVendor).setOnClickListener(v -> confirmSignOut());
        MarketRepository.init(this);
        MarketRepository.get().sellerProductsForAccount(UserSession.get().getAccountId()).observe(this, values -> {
            sellerListings = values == null ? new ArrayList<>() : values; renderListings(selectedStatus);
        });
    }

    private void renderListings(String status) {
        selectedStatus = status;
        listingContainer.removeAllViews(); int count = 0, low = 0;
        for (Product product : sellerListings) {
            if ("LOW_STOCK".equals(product.listingStatus)) low++;
            if (status != null && !status.equals(product.listingStatus)) continue;
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(12, 12, 12, 12); card.setBackgroundResource(R.drawable.bg_shelf_card);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.bottomMargin = 12; card.setLayoutParams(params);
            TextView row = new TextView(this);
            row.setText(product.title + "\nZMW " + String.format(java.util.Locale.ROOT, "%.2f", product.price)
                    + " / " + product.priceUnit + "  ·  " + product.listingStatus + "  ·  " + product.stockQuantity + " in stock");
            row.setTextColor(getColor(R.color.blue_900)); row.setTextSize(16); row.setTypeface(null, Typeface.BOLD);
            row.setPadding(8, 8, 8, 8); card.addView(row);
            Button edit = action(product.isDraft ? "Resume draft" : "Edit listing", "edit:" + product.id);
            edit.setOnClickListener(v -> startActivity(new Intent(this, NewListingActivity.class).putExtra(NewListingActivity.EXTRA_PRODUCT_ID, product.id)));
            card.addView(edit);
            if (!product.isDraft) {
                Button stock = action("Adjust stock", "stock:" + product.id); stock.setOnClickListener(v -> adjustStock(product)); card.addView(stock);
            }
            Button delete = action("Delete listing", "delete:" + product.id); delete.setOnClickListener(v -> confirmDelete(product)); card.addView(delete);
            listingContainer.addView(card); count++;
        }
        if (count == 0) {
            TextView empty = new TextView(this); empty.setText("No listings in this group. Create a listing to get started."); empty.setPadding(16, 24, 16, 24); listingContainer.addView(empty);
        }
        summary.setText(sellerListings.size() + " saved listings · " + low + " need stock attention");
    }
    private Button action(String label, String tag) {
        com.google.android.material.button.MaterialButton button = new com.google.android.material.button.MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(label); button.setTag(tag); return button;
    }
    private void adjustStock(Product product) {
        EditText input = new EditText(this); input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint("Available stock"); input.setText(String.valueOf(product.stockQuantity)); input.selectAll();
        AlertDialog dialog = new AlertDialog.Builder(this).setIcon(R.drawable.ic_soweto_emblem)
                .setTitle("Stock for " + product.title).setView(input)
                .setPositiveButton("Save stock", null).setNegativeButton("Cancel", null).create();
        dialog.setOnShowListener(shown -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int quantity;
            try { quantity = Integer.parseInt(input.getText().toString().trim()); }
            catch (NumberFormatException invalid) { input.setError("Enter a whole stock quantity"); return; }
            if (quantity < 0) { input.setError("Stock cannot be negative"); return; }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            MarketRepository.get().updateOwnedStock(product.id, UserSession.get().getAccountId(), quantity, result -> {
                if (isDestroyed()) return;
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                if (!result.isSuccess()) { input.setError(result.message); return; }
                dialog.dismiss();
            });
        })); dialog.show();
    }
    private void confirmDelete(Product product) {
        new AlertDialog.Builder(this).setIcon(R.drawable.ic_soweto_emblem).setTitle("Delete listing?")
                .setMessage("Remove " + product.title + " from your shelf? Existing order history stays available.")
                .setNegativeButton("Cancel", null).setPositiveButton("Delete", (dialog, which) ->
                        MarketRepository.get().deleteOwnedProduct(product.id, UserSession.get().getAccountId(), result -> {
                            if (!result.isSuccess() && !isDestroyed()) new AlertDialog.Builder(this).setTitle("Listing not deleted")
                                    .setMessage(result.message).setPositiveButton("OK", null).show();
                        })).show();
    }
    @Override protected void onResume() {
        super.onResume();
        if (profileAccountId != null && (!UserSession.get().isAuthenticated() || !profileAccountId.equals(UserSession.get().getAccountId()))) finish();
    }

    private void editAddress(CustomerRepository repository, String accountId) {
        EditText input = new EditText(this); input.setHint("Delivery address");
        new AlertDialog.Builder(this).setTitle("Delivery address").setView(input)
                .setPositiveButton("Save", (d,w) -> repository.saveAddress(accountId, "Home", input.getText().toString().trim()))
                .setNegativeButton("Cancel", null).show();
    }
    private void confirmSignOut() {
        new AlertDialog.Builder(this).setIcon(R.drawable.ic_soweto_emblem).setTitle("Sign out?")
                .setMessage("Your local account and marketplace data will stay on this device.")
                .setPositiveButton("Sign out", (d,w) -> signOut()).setNegativeButton("Cancel", null).show();
    }
    private void signOut() {
        UserSession.get().logout(); Intent intent = new Intent(this, RoleSelectionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); startActivity(intent); finish();
    }
}
