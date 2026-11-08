package com.example.sowetomarketplace.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.RoleSelectionActivity;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.AdminRepository;
import com.google.android.material.button.MaterialButton;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

public class AdminActivity extends AppCompatActivity {
    private String actorId;
    private AdminRepository repository;
    private LinearLayout vendors;
    private LinearLayout categories;
    private LinearLayout events;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!authorized()) { leave(); return; }
        actorId = UserSession.get().getAccountId();
        setContentView(R.layout.activity_admin);
        vendors = findViewById(R.id.containerAdminVendors);
        categories = findViewById(R.id.containerAdminCategories);
        events = findViewById(R.id.containerAdminEvents);
        repository = AdminRepository.get(this);
        findViewById(R.id.buttonAdminBack).setOnClickListener(view -> finish());
        EditText input = findViewById(R.id.editAdminCategory);
        MaterialButton add = findViewById(R.id.buttonAdminAddCategory);
        add.setOnClickListener(view -> {
            add.setEnabled(false);
            repository.addCategory(input.getText().toString(), result -> runOnUiThread(() -> {
                if (isFinishing() || !authorized()) return;
                add.setEnabled(true);
                if (result.isSuccess()) { input.setText(""); message("Category added"); }
                else input.setError(result.message);
            }));
        });
        repository.accounts().observe(this, this::showAccounts);
        repository.categories().observe(this, this::showCategories);
        repository.events().observe(this, this::showEvents);
        repository.status().observe(this, value -> {
            if (value != null && !value.isEmpty()) message(value);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (!isFinishing() && !authorized()) leave();
    }

    private boolean authorized() {
        UserSession session = UserSession.get();
        return session.isAuthenticated() && session.isAdmin()
                && (actorId == null || actorId.equals(session.getAccountId()));
    }
    private void leave() {
        message("Sign in as an administrator to open this page");
        startActivity(new Intent(this, RoleSelectionActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }

    private void showAccounts(List<AccountEntity> accounts) {
        vendors.removeAllViews();
        if (accounts == null) return;
        ((TextView) findViewById(R.id.textAdminSummary)).setText(accounts.size() + " registered accounts");
        int count = 0;
        for (AccountEntity account : accounts) {
            if (!"SELLER".equals(account.role)) continue;
            count++;
            String name = account.storeName == null || account.storeName.isEmpty() ? account.displayName : account.storeName;
            vendors.addView(text(name + " · " + (account.verified ? "Verified" : "Not verified") + "\n" + account.normalizedEmail));
            MaterialButton toggle = button(account.verified ? "Remove verification" : "Verify vendor");
            toggle.setOnClickListener(view -> {
                toggle.setEnabled(false);
                repository.setVerified(account.accountId, !account.verified, result -> runOnUiThread(() -> {
                    if (isFinishing() || !authorized()) return;
                    toggle.setEnabled(true);
                    message(result.isSuccess() ? "Verification updated" : result.message);
                }));
            });
            vendors.addView(toggle);
        }
        if (count == 0) vendors.addView(text("No vendor accounts yet"));
    }

    private void showCategories(List<CategoryEntity> rows) {
        categories.removeAllViews();
        if (rows == null || rows.isEmpty()) { categories.addView(text("No categories yet")); return; }
        for (CategoryEntity category : rows) {
            MaterialButton remove = button(category.name + " · Remove");
            remove.setOnClickListener(view -> new AlertDialog.Builder(this)
                    .setTitle("Remove " + category.name + "?")
                    .setMessage("Existing listings keep their category text.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove", (dialog, which) -> repository.deleteCategory(category.categoryId,
                            result -> runOnUiThread(() -> { if (!isFinishing()) message(result.isSuccess() ? "Category removed" : result.message); })))
                    .show());
            categories.addView(remove);
        }
    }

    private void showEvents(List<ActivityEventEntity> rows) {
        events.removeAllViews();
        if (rows == null || rows.isEmpty()) { events.addView(text("No recorded actions yet")); return; }
        for (ActivityEventEntity event : rows) events.addView(text(event.action + "\n"
                + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(event.createdAt))));
    }

    private TextView text(String value) {
        TextView text = new TextView(this);
        text.setText(value); text.setTextSize(16); text.setTextColor(getColor(R.color.ink_700));
        text.setPadding(0, dp(14), 0, dp(8));
        return text;
    }
    private MaterialButton button(String label) {
        MaterialButton button = new MaterialButton(this);
        button.setText(label); button.setMinHeight(dp(48));
        button.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return button;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private void message(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }
}
