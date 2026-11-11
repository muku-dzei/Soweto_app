package com.example.sowetomarketplace;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import com.example.sowetomarketplace.auth.RoleContract;
import com.example.sowetomarketplace.data.model.UserSession;

public class RoleSelectionActivity extends AppCompatActivity {


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_role_selection);

        Button customerButton = findViewById(R.id.customerButton);
        Button vendorButton = findViewById(R.id.vendorButton);
        customerButton.setOnClickListener(v -> openLogin(UserSession.UserRole.CUSTOMER));
        vendorButton.setOnClickListener(v -> openLogin(UserSession.UserRole.SELLER));
        // Owner entry opens authentication only; it never grants administrator access.
        findViewById(R.id.roleEmblem).setOnLongClickListener(v -> {
            openLogin(UserSession.UserRole.ADMIN);
            return true;
        });
        findViewById(R.id.connectionButton).setOnClickListener(v -> startActivity(new Intent(this, com.example.sowetomarketplace.ui.settings.ConnectionSettingsActivity.class)));
    }

    private void openLogin(UserSession.UserRole role) {
        Intent intent = new Intent(this, com.example.sowetomarketplace.ui.login.LoginActivity.class);
        RoleContract.putRole(intent, role);
        startActivity(intent);
    }


}
