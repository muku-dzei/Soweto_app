package com.example.sowetomarketplace;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

public class RoleSelectionActivity extends AppCompatActivity {


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_role_selection);

        Button customerButton = findViewById(R.id.customerButton);
        Button vendorButton = findViewById(R.id.vendorButton);
        Button adminButton = findViewById(R.id.adminButton);

        customerButton.setOnClickListener(v -> openLogin("Customer"));
        vendorButton.setOnClickListener(v -> openLogin("Vendor"));
        adminButton.setOnClickListener(v -> openLogin("Administrator"));
    }

    private void openLogin(String role) {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.putExtra("USER_ROLE", role);
        startActivity(intent);
    }


}
