package com.example.sowetomarketplace;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class LoginActivity extends AppCompatActivity {


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        String role = getIntent().getStringExtra("USER_ROLE");

        TextView loginTitle = findViewById(R.id.loginTitle);
        EditText emailInput = findViewById(R.id.emailInput);
        EditText passwordInput = findViewById(R.id.passwordInput);
        Button loginButton = findViewById(R.id.loginButton);

        if (role == null) {
            role = "Customer";
        }

        loginTitle.setText(role + " Login");

        loginButton.setOnClickListener(v -> {
            String email = emailInput.getText().toString().trim();
            String password = passwordInput.getText().toString();

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this,
                        "Please enter your email and password",
                        Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this,
                        "Login interface ready. Authentication is not connected yet.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }


}
