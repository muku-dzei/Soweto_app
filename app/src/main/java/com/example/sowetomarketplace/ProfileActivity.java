package com.example.sowetomarketplace;

import android.os.Bundle;
import android.content.Intent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.auth.RoleContract;
import com.example.sowetomarketplace.ui.listing.NewListingActivity;

public class ProfileActivity extends AppCompatActivity {

    private Button btnNewListing;
    private TextView segToday, segAll, segPaused;
    private EditText inputSearchShelf;
    private Button btnShowMore;
    private Button btnExpandPaused;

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
            findViewById(R.id.btnLogoutCustomer).setOnClickListener(v -> signOut());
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

        btnNewListing.setOnClickListener(v -> startActivity(new Intent(this, NewListingActivity.class)));

        segToday.setOnClickListener(v -> {
            setActiveSegment(segToday);
            Toast.makeText(this, "Showing items needing attention today", Toast.LENGTH_SHORT).show();
        });

        segAll.setOnClickListener(v -> {
            setActiveSegment(segAll);
            Toast.makeText(this, "Showing all 14 items on your shelf", Toast.LENGTH_SHORT).show();
        });

        segPaused.setOnClickListener(v -> {
            setActiveSegment(segPaused);
            Toast.makeText(this, "Showing 3 paused items", Toast.LENGTH_SHORT).show();
        });

        btnShowMore.setOnClickListener(v ->
                Toast.makeText(this, "Showing remaining items...", Toast.LENGTH_SHORT).show()
        );

        btnExpandPaused.setOnClickListener(v ->
                Toast.makeText(this, "Expanded paused items fold", Toast.LENGTH_SHORT).show()
        );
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
