package com.example.sowetomarketplace;

import android.os.Bundle;
import android.content.Intent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;

import androidx.appcompat.app.AppCompatActivity;

import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.auth.RoleContract;
import com.example.sowetomarketplace.ui.listing.NewListingActivity;
import com.example.sowetomarketplace.data.repo.CustomerRepository;
import com.example.sowetomarketplace.data.repo.DemoOrderRepository;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.example.sowetomarketplace.data.model.Product;
import java.util.ArrayList;
import java.util.List;

public class ProfileActivity extends AppCompatActivity {

    private Button btnNewListing;
    private TextView segToday, segAll, segPaused;
    private EditText inputSearchShelf;
    private Button btnShowMore;
    private Button btnExpandPaused;
    private TextView textShelfResults;
    private List<Product> sellerListings = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!UserSession.get().isSeller()) {
            setContentView(R.layout.activity_customer_profile);
            ((TextView) findViewById(R.id.textCustomerName)).setText(UserSession.get().getUserName().isEmpty() ? "My profile" : UserSession.get().getUserName());
            findViewById(R.id.btnOpenVendorAccount).setOnClickListener(v -> {
                Intent intent = new Intent(this, com.example.sowetomarketplace.ui.login.LoginActivity.class);
                RoleContract.putRole(intent, UserSession.UserRole.SELLER);
                startActivity(intent);
            });
            String email = UserSession.get().getEmail();
            CustomerRepository customers = CustomerRepository.get(this);
            customers.favorites(email).observe(this, values -> ((TextView)findViewById(R.id.textFavoriteCount)).setText("♡  " + (values == null ? 0 : values.size()) + " saved favourites"));
            customers.address(email).observe(this, value -> ((TextView)findViewById(R.id.textAddress)).setText(value == null ? "⌂  Add delivery address" : "⌂  " + value.addressLine));
            DemoOrderRepository.get(this).orders(email).observe(this, values -> ((TextView)findViewById(R.id.textOrderCount)).setText("▤  " + (values == null ? 0 : values.size()) + " demo orders"));
            findViewById(R.id.textAddress).setOnClickListener(v -> editAddress(customers, email));
            findViewById(R.id.btnLogoutCustomer).setOnClickListener(v -> confirmSignOut());
            return;
        }
        setContentView(R.layout.activity_profile);

        btnNewListing = findViewById(R.id.btnNewListing);
        segToday = findViewById(R.id.segToday);
        segAll = findViewById(R.id.segAll);
        segPaused = findViewById(R.id.segPaused);
        inputSearchShelf = findViewById(R.id.inputSearchShelf);
        btnShowMore = findViewById(R.id.btnShowMore);
        btnExpandPaused = findViewById(R.id.btnExpandPaused);
        textShelfResults = findViewById(R.id.textShelfResults);

        btnNewListing.setOnClickListener(v -> startActivity(new Intent(this, NewListingActivity.class)));

        segToday.setOnClickListener(v -> {
            setActiveSegment(segToday);
            showListings("LOW_STOCK");
        });

        segAll.setOnClickListener(v -> {
            setActiveSegment(segAll);
            showListings(null);
        });

        segPaused.setOnClickListener(v -> {
            setActiveSegment(segPaused);
            showListings("PAUSED");
        });

        btnShowMore.setOnClickListener(v ->
                Toast.makeText(this, "Showing remaining items...", Toast.LENGTH_SHORT).show()
        );

        btnExpandPaused.setOnClickListener(v ->
                showListings("PAUSED")
        );
        findViewById(R.id.btnLogoutVendor).setOnClickListener(v -> confirmSignOut());
        MarketRepository.init(getApplicationContext());
        MarketRepository.get().sellerProducts(UserSession.get().getStoreName()).observe(this, values -> {
            sellerListings = values == null ? new ArrayList<>() : values;
            showListings(null);
        });
    }

    private void showListings(String status) {
        if (textShelfResults == null) return;
        StringBuilder output = new StringBuilder(); int count = 0;
        for (Product product : sellerListings) {
            if (status == null || status.equals(product.listingStatus)) {
                output.append(product.title).append("  ·  ").append(product.listingStatus).append("  ·  ").append(product.stockQuantity).append(" in stock\n"); count++;
            }
        }
        textShelfResults.setText(count == 0 ? "No saved listings in this group." : count + " saved listings\n\n" + output);
    }

    private void editAddress(CustomerRepository repository, String email) {
        EditText input = new EditText(this); input.setHint("Delivery address");
        new AlertDialog.Builder(this).setTitle("Delivery address").setView(input)
                .setPositiveButton("Save", (d,w) -> repository.saveAddress(email, "Home", input.getText().toString().trim()))
                .setNegativeButton("Cancel", null).show();
    }

    private void confirmSignOut() {
        new AlertDialog.Builder(this).setIcon(R.drawable.ic_soweto_emblem).setTitle("Sign out?")
                .setMessage("You can choose Customer or Vendor again next time.")
                .setPositiveButton("Sign out", (d,w) -> signOut()).setNegativeButton("Cancel", null).show();
    }

    private void signOut() {
        UserSession.get().logout();
        Intent intent = new Intent(this, RoleSelectionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setActiveSegment(TextView active) {
        segToday.setBackground(null);
        segToday.setTextColor(getColor(R.color.shelf_secondary));

        segAll.setBackground(null);
        segAll.setTextColor(getColor(R.color.shelf_secondary));

        segPaused.setBackground(null);
        segPaused.setTextColor(getColor(R.color.shelf_secondary));

        active.setBackground(getDrawable(R.drawable.bg_segment_active));
        active.setTextColor(getColor(R.color.white));
    }
}
