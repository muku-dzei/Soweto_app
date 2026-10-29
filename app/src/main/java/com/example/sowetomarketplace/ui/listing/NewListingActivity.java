package com.example.sowetomarketplace.ui.listing;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.net.Uri;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.IOException;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.auth.RoleGuard;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.MarketRepository;

public class NewListingActivity extends AppCompatActivity {
    private ListingDraftViewModel draft;
    private Uri cameraUri;
    private Uri selectedImageUri;
    private final ActivityResultLauncher<String> galleryLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> { if (uri != null) selectedImageUri = uri; });
    private final ActivityResultLauncher<Uri> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), success -> { if (success) selectedImageUri = cameraUri; });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!RoleGuard.requireSeller(this)) return;
        setContentView(R.layout.activity_new_listing);
        draft = new ViewModelProvider(this).get(ListingDraftViewModel.class);

        EditText title = findViewById(R.id.editListingTitle);
        EditText description = findViewById(R.id.editListingDescription);
        EditText price = findViewById(R.id.editListingPrice);
        EditText stock = findViewById(R.id.editListingStock);
        TextView category = findViewById(R.id.textSuggestedCategory);
        TextView guidance = findViewById(R.id.textPriceGuidance);

        title.setText(draft.title.getValue()); description.setText(draft.description.getValue());
        price.setText(draft.price.getValue()); stock.setText(String.valueOf(draft.stock.getValue()));
        title.addTextChangedListener(new SimpleTextWatcher(value -> {
            draft.title.setValue(value);
            MarketConnectAiService.AIResult<MarketConnectAiService.ProductCategorisation> result =
                    MarketConnectAiService.getInstance().service().categoriseProduct(
                            new MarketConnectAiService.ProductDraft(value, description.getText().toString(), ""));
            if (result instanceof MarketConnectAiService.AIResult.Success) {
                MarketConnectAiService.ProductCategorisation data =
                        ((MarketConnectAiService.AIResult.Success<MarketConnectAiService.ProductCategorisation>) result).data();
                String label = data.category.isKnown() ? data.category.label() : "Home & Decor";
                draft.category.setValue(label); category.setText("Suggested category: " + label);
            }
        }));

        findViewById(R.id.buttonTakePhoto).setOnClickListener(v -> {
            try {
                File directory = new File(getFilesDir(), "listing-images");
                if (!directory.isDirectory()) directory.mkdirs();
                cameraUri = FileProvider.getUriForFile(this, getPackageName() + ".files", File.createTempFile("listing-", ".jpg", directory));
                cameraLauncher.launch(cameraUri);
            } catch (IOException error) { Toast.makeText(this, "Camera unavailable. Choose a gallery photo instead.", Toast.LENGTH_SHORT).show(); }
        });
        findViewById(R.id.buttonChoosePhoto).setOnClickListener(v -> galleryLauncher.launch("image/*"));
        findViewById(R.id.buttonSaveDraft).setOnClickListener(v -> save(true));
        findViewById(R.id.buttonPublishListing).setOnClickListener(v -> save(false));
        guidance.setText("Price guidance: compare similar local listings before publishing.");
    }

    private void save(boolean asDraft) {
        EditText title = findViewById(R.id.editListingTitle);
        EditText description = findViewById(R.id.editListingDescription);
        EditText price = findViewById(R.id.editListingPrice);
        EditText stock = findViewById(R.id.editListingStock);
        if (title.getText().toString().trim().isEmpty()) { title.setError("Product title is required"); return; }
        double amount;
        int quantity;
        try { amount = Double.parseDouble(price.getText().toString()); quantity = Integer.parseInt(stock.getText().toString()); }
        catch (Exception error) { price.setError("Enter a valid price and stock quantity"); return; }
        if (amount <= 0 || quantity < 0) { price.setError("Enter a positive price and valid stock quantity"); return; }
        Product product = new Product("listing-" + System.currentTimeMillis(), title.getText().toString().trim(),
                description.getText().toString().trim(), draft.category.getValue(), amount, "ZMW", selectedImageUri == null ? "" : selectedImageUri.toString(),
                UserSession.get().getStoreName(), "", 0, 0, false);
        product.stockQuantity = Math.max(0, quantity); product.isDraft = asDraft;
        product.pickupEnabled = ((android.widget.CheckBox)findViewById(R.id.checkPickup)).isChecked();
        product.deliveryEnabled = ((android.widget.CheckBox)findViewById(R.id.checkDelivery)).isChecked();
        product.sellerLocation = "Soweto Market, Lusaka";
        product.listingStatus = asDraft ? "DRAFT" : (quantity <= 2 ? "LOW_STOCK" : "LIVE");
        MarketRepository.get().addProduct(product, () -> { Toast.makeText(this, asDraft ? "Draft saved" : "Listing published", Toast.LENGTH_LONG).show(); finish(); });
    }

    private static class SimpleTextWatcher implements android.text.TextWatcher {
        interface Listener { void changed(String value); }
        private final Listener listener; SimpleTextWatcher(Listener listener) { this.listener = listener; }
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        public void onTextChanged(CharSequence s, int start, int before, int count) { listener.changed(s == null ? "" : s.toString()); }
        public void afterTextChanged(android.text.Editable s) {}
    }
}
