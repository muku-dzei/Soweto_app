package com.example.sowetomarketplace.ui.login;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.sowetomarketplace.MainActivity;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.model.UserSession;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends AppCompatActivity {

    private UserSession.UserRole currentRole = UserSession.UserRole.CUSTOMER;

    private TextView tvSubtitle;
    private TextView tvRoleHeader;
    private TextView tvRoleNote;
    private TextInputLayout tilEmail;
    private TextInputEditText etEmail;
    private TextInputLayout tilPassword;
    private TextInputEditText etPassword;
    private TextInputLayout tilExtraField;
    private TextInputEditText etExtraField;
    private MaterialButton btnSignIn;
    private LinearLayout layoutSignUp;
    private TextView tvSignUpPrefix;
    private TextView tvSignUp;
    private TextView tvAdminPortal;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        View root = findViewById(R.id.login_root);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        initViews();
        setupRoleToggle();
        setupClickListeners();
        String requestedRole = getIntent().getStringExtra("USER_ROLE");
        if ("Vendor".equals(requestedRole)) {
            ((MaterialButtonToggleGroup) findViewById(R.id.toggleGroupRoles)).check(R.id.btnRoleSeller);
            updateRoleUi(UserSession.UserRole.SELLER);
        } else {
            updateRoleUi(UserSession.UserRole.CUSTOMER);
        }
        if ("Administrator".equals(requestedRole)) showAdminLoginDialog();
    }

    private void initViews() {
        tvSubtitle = findViewById(R.id.tvSubtitle);
        tvRoleHeader = findViewById(R.id.tvRoleHeader);
        tvRoleNote = findViewById(R.id.tvRoleNote);
        tilEmail = findViewById(R.id.tilEmail);
        etEmail = findViewById(R.id.etEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etPassword = findViewById(R.id.etPassword);
        tilExtraField = findViewById(R.id.tilExtraField);
        etExtraField = findViewById(R.id.etExtraField);
        btnSignIn = findViewById(R.id.btnSignIn);
        layoutSignUp = findViewById(R.id.layoutSignUp);
        tvSignUpPrefix = findViewById(R.id.tvSignUpPrefix);
        tvSignUp = findViewById(R.id.tvSignUp);
        tvAdminPortal = findViewById(R.id.tvAdminPortal);
    }

    private void setupRoleToggle() {
        MaterialButtonToggleGroup toggleGroup = findViewById(R.id.toggleGroupRoles);
        toggleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;

            if (checkedId == R.id.btnRoleCustomer) {
                updateRoleUi(UserSession.UserRole.CUSTOMER);
            } else if (checkedId == R.id.btnRoleSeller) {
                updateRoleUi(UserSession.UserRole.SELLER);
            }
        });
    }

    private void updateRoleUi(UserSession.UserRole role) {
        currentRole = role;

        tilEmail.setError(null);
        tilPassword.setError(null);
        tilExtraField.setError(null);

        if (role == UserSession.UserRole.CUSTOMER) {
            tvSubtitle.setText("Connect with local makers & growers");
            tvRoleHeader.setText("Customer Sign In");
            tvRoleNote.setText("Browse & purchase goods from local Soweto entrepreneurs.");
            tilEmail.setHint("Email or Mobile Number");
            tilExtraField.setVisibility(View.GONE);
            btnSignIn.setText("Sign In as Customer");
            layoutSignUp.setVisibility(View.VISIBLE);
            tvSignUpPrefix.setText("Don't have an account? ");
            tvSignUp.setText("Sign Up");
            etEmail.setText("buyer@soweto.com");
            etPassword.setText("password123");
        } else if (role == UserSession.UserRole.SELLER) {
            tvSubtitle.setText("Grow your local Soweto business");
            tvRoleHeader.setText("Seller Sign In");
            tvRoleNote.setText("Manage your store, inventory, and orders.");
            tilEmail.setHint("Business Email or Phone");
            tilExtraField.setVisibility(View.VISIBLE);
            tilExtraField.setHint("Store Name or Vendor ID");
            btnSignIn.setText("Sign In as Seller");
            layoutSignUp.setVisibility(View.VISIBLE);
            tvSignUpPrefix.setText("Want to sell on Soweto Marketplace? ");
            tvSignUp.setText("Register Shop");
            etEmail.setText("seller@soweto.com");
            etPassword.setText("sellerpass");
            etExtraField.setText("Chikondi Woodworks");
        }
    }

    private void setupClickListeners() {
        btnSignIn.setOnClickListener(v -> attemptLogin());

        TextView tvForgotPassword = findViewById(R.id.tvForgotPassword);
        if (tvForgotPassword != null) {
            tvForgotPassword.setOnClickListener(v ->
                    Toast.makeText(this, "Password reset link sent.", Toast.LENGTH_SHORT).show()
            );
        }

        tvSignUp.setOnClickListener(v -> {
            String target = currentRole == UserSession.UserRole.SELLER ? "Merchant registration" : "Customer registration";
            Toast.makeText(this, target + " flow coming soon!", Toast.LENGTH_SHORT).show();
        });

        if (tvAdminPortal != null) {
            tvAdminPortal.setOnClickListener(v -> showAdminLoginDialog());
        }
    }

    private void showAdminLoginDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 16);

        final EditText etAdminEmail = new EditText(this);
        etAdminEmail.setHint("Admin Email (" + UserSession.ADMIN_EMAIL + ")");
        etAdminEmail.setText(UserSession.ADMIN_EMAIL);
        layout.addView(etAdminEmail);

        final EditText etAdminPasskey = new EditText(this);
        etAdminPasskey.setHint("Admin Passkey (" + UserSession.ADMIN_PASSKEY + ")");
        etAdminPasskey.setText(UserSession.ADMIN_PASSKEY);
        etAdminPasskey.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etAdminPasskey);

        new AlertDialog.Builder(this)
                .setTitle("🔐 Pre-configured Admin Access")
                .setMessage("Enter the system administrator credentials below:")
                .setView(layout)
                .setPositiveButton("Sign In as Admin", (dialog, which) -> {
                    String email = etAdminEmail.getText().toString().trim();
                    String passkey = etAdminPasskey.getText().toString().trim();

                    if (UserSession.ADMIN_EMAIL.equalsIgnoreCase(email) && UserSession.ADMIN_PASSKEY.equals(passkey)) {
                        UserSession.get().loginAsAdmin(email);
                        Toast.makeText(this, "Welcome Administrator!", Toast.LENGTH_LONG).show();
                        navigateToMain();
                    } else {
                        Toast.makeText(this, "Invalid Admin Credentials. Try " + UserSession.ADMIN_EMAIL + " / " + UserSession.ADMIN_PASSKEY, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void attemptLogin() {
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilExtraField.setError(null);

        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";
        String extraField = etExtraField.getText() != null ? etExtraField.getText().toString().trim() : "";

        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Email or username is required");
            etEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("Password is required");
            etPassword.requestFocus();
            return;
        }

        if (currentRole == UserSession.UserRole.SELLER) {
            String storeName = TextUtils.isEmpty(extraField) ? "Chikondi Woodworks" : extraField;
            UserSession.get().loginAsSeller("Chikondi Seller", email, storeName);
            Toast.makeText(this, "Logged in as Seller: " + storeName, Toast.LENGTH_LONG).show();
        } else {
            UserSession.get().loginAsCustomer("Lindiwe M.", email);
            Toast.makeText(this, "Welcome back, Lindiwe M.!", Toast.LENGTH_LONG).show();
        }

        navigateToMain();
    }

    private void navigateToMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}
