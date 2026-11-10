package com.example.sowetomarketplace.ui.login;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.sowetomarketplace.MainActivity;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.RoleSelectionActivity;
import com.example.sowetomarketplace.auth.RoleContract;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.AccountRepository;
import com.example.sowetomarketplace.data.repo.RepositoryResult;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends AppCompatActivity {
    private UserSession.UserRole currentRole;
    private boolean registering;
    private boolean firstAdmin;
    private AccountRepository accounts;
    private TextView roleHeader, roleNote, signUpPrefix, signUp;
    private TextInputLayout emailLayout, passwordLayout, displayNameLayout, storeLayout;
    private TextInputEditText email, password, displayName, storeName;
    private MaterialButton submit;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_login);
        currentRole = RoleContract.readRole(getIntent());
        if (currentRole == null) { startActivity(new Intent(this, RoleSelectionActivity.class)); finish(); return; }
        accounts = AccountRepository.get(this);
        bindViews(); render();
        if (currentRole == UserSession.UserRole.ADMIN && !com.example.sowetomarketplace.data.remote.RemoteConfig.enabled()) {
            com.example.sowetomarketplace.data.local.AppDatabase db=com.example.sowetomarketplace.data.local.AppDatabase.getDatabase(this);
            com.example.sowetomarketplace.data.local.AppDatabase.databaseWriteExecutor.execute(() -> {
                boolean missing=db.accountDao().countByRole("ADMIN")==0;
                runOnUiThread(() -> { firstAdmin=missing;registering=missing;render(); });
            });
        }
        submit.setOnClickListener(v -> submit());
        signUp.setOnClickListener(v -> { registering = !registering; clearErrors(); render(); });
        findViewById(R.id.tvForgotPassword).setOnClickListener(v -> Toast.makeText(this,
                "Password reset requires the future connected service.", Toast.LENGTH_LONG).show());
    }

    private void bindViews() {
        roleHeader = findViewById(R.id.tvRoleHeader); roleNote = findViewById(R.id.tvRoleNote);
        signUpPrefix = findViewById(R.id.tvSignUpPrefix); signUp = findViewById(R.id.tvSignUp);
        emailLayout = findViewById(R.id.tilEmail); passwordLayout = findViewById(R.id.tilPassword);
        displayNameLayout = findViewById(R.id.tilDisplayName); storeLayout = findViewById(R.id.tilExtraField);
        email = findViewById(R.id.etEmail); password = findViewById(R.id.etPassword);
        displayName = findViewById(R.id.etDisplayName); storeName = findViewById(R.id.etExtraField);
        submit = findViewById(R.id.btnSignIn);
    }

    private void render() {
        boolean seller = currentRole == UserSession.UserRole.SELLER;
        boolean admin = currentRole == UserSession.UserRole.ADMIN;
        ((TextView)findViewById(R.id.tvSubtitle)).setText(seller ? "Grow your local Soweto business" : "Connect with local makers & growers");
        roleHeader.setText((admin ? "Administrator" : seller ? "Vendor" : "Customer") + (registering ? " Setup" : " Sign In"));
        roleNote.setText(registering ? (seller ? "You can use your customer email to create a separate vendor account."
                : "Create a customer account to shop and track your orders.")
                : seller ? "Manage your store, inventory, and local orders." : "Browse and purchase from local entrepreneurs.");
        displayNameLayout.setVisibility(registering ? View.VISIBLE : View.GONE);
        storeLayout.setVisibility(registering && seller ? View.VISIBLE : View.GONE);
        storeLayout.setHint("Store name"); emailLayout.setHint("Email address");
        submit.setText(registering ? "Create " + (seller ? "Vendor" : "Customer") + " Account" : "Sign In as " + (seller ? "Vendor" : "Customer"));
        signUpPrefix.setText(registering ? "Already have an account? " : "New to Soweto Marketplace? ");
        signUp.setText(registering ? "Sign In" : "Create Account");
        if (admin) {
            roleNote.setText(firstAdmin ? "Create the first administrator for this device's local demo. Choose your own strong password." : "Use your administrator account. Shared-market administrator credentials are configured by the server owner.");
            submit.setText(registering ? "Set up local administrator" : "Sign In as Administrator");
            signUp.setVisibility(firstAdmin ? View.VISIBLE : View.GONE); signUpPrefix.setVisibility(firstAdmin ? View.VISIBLE : View.GONE);
        }
    }

    private void submit() {
        clearErrors(); setBusy(true);
        String emailValue = text(email), passwordValue = password.getText() == null ? "" : password.getText().toString();
        AccountRepository.Callback callback = result -> runOnUiThread(() -> handle(result));
        if (registering && currentRole == UserSession.UserRole.ADMIN) com.example.sowetomarketplace.data.repo.AdminRepository.get(this).setupFirstAdmin(emailValue, passwordValue, text(displayName), value -> runOnUiThread(() -> handle(value)));
        else if (registering) accounts.register(currentRole, emailValue, passwordValue, text(displayName), text(storeName), callback);
        else accounts.signIn(currentRole, emailValue, passwordValue, callback);
    }

    private void handle(RepositoryResult<com.example.sowetomarketplace.data.local.AccountEntity> result) {
        setBusy(false); render();
        if (!result.isSuccess()) {
            TextInputLayout target = result.code == RepositoryResult.Code.INVALID_CREDENTIALS || result.code == RepositoryResult.Code.DUPLICATE_EMAIL || result.code == RepositoryResult.Code.ROLE_MISMATCH ? emailLayout : passwordLayout;
            target.setError(result.message); return;
        }
        UserSession.get().authenticate(result.value);
        com.example.sowetomarketplace.data.repo.CartRepository.init(this);
        if (UserSession.get().isCustomer()) com.example.sowetomarketplace.data.repo.CartRepository.get().loadForAccount(UserSession.get().getAccountId());
        com.example.sowetomarketplace.data.remote.RemoteSync.refresh();
        Toast.makeText(this, registering ? "Account created" : "Welcome back", Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, UserSession.get().isAdmin() ? com.example.sowetomarketplace.ui.admin.AdminActivity.class : MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent); finish();
    }

    private void setBusy(boolean busy) { submit.setEnabled(!busy); submit.setText(busy ? "Please wait…" : submit.getText()); }
    private void clearErrors() { emailLayout.setError(null); passwordLayout.setError(null); displayNameLayout.setError(null); storeLayout.setError(null); }
    private String text(TextInputEditText input) { return input.getText() == null ? "" : input.getText().toString().trim(); }
}
