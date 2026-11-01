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
import java.io.InputStream;
import java.io.FileOutputStream;
import java.util.UUID;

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
            new ActivityResultContracts.GetContent(), uri -> { if (uri != null) retainGalleryImage(uri); });
    private final ActivityResultLauncher<Uri> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), success -> { if (success) selectedImageUri = cameraUri; });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!RoleGuard.requireSeller(this)) return;
        setContentView(R.layout.activity_new_listing);
        draft = new ViewModelProvider(this).get(ListingDraftViewModel.class);
        if (draft.imageUri.getValue() != null && !draft.imageUri.getValue().isEmpty()) selectedImageUri = Uri.parse(draft.imageUri.getValue());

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
                cameraLauncher.launch(cameraUri); draft.imageUri.setValue(cameraUri.toString());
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
        boolean pickup = ((android.widget.CheckBox)findViewById(R.id.checkPickup)).isChecked();
        boolean delivery = ((android.widget.CheckBox)findViewById(R.id.checkDelivery)).isChecked();
        ListingValidator.Result result = new ListingValidator().validate(title.getText().toString(), price.getText().toString(), stock.getText().toString(), pickup, delivery);
        if (!result.valid) { price.setError(result.message); return; }
        String id = draft.listingId.getValue() == null || draft.listingId.getValue().isEmpty() ? "listing-" + UUID.randomUUID() : draft.listingId.getValue();
        Product product = new Product(id, title.getText().toString().trim(),
                description.getText().toString().trim(), draft.category.getValue(), result.price, "ZMW", selectedImageUri == null ? "" : selectedImageUri.toString(),
                UserSession.get().getStoreName(), "", 0, 0, false);
        product.stockQuantity = result.stock; product.isDraft = asDraft;
        product.pickupEnabled = pickup; product.deliveryEnabled = delivery;
        product.sellerLocation = "Soweto Market, Lusaka";
        product.listingStatus = asDraft ? "DRAFT" : (result.stock <= 2 ? "LOW_STOCK" : "LIVE");
        MarketRepository.get().saveOwnedProduct(product, UserSession.get().getAccountId(), saved -> {
            if (!saved.isSuccess()) { Toast.makeText(this, saved.message, Toast.LENGTH_LONG).show(); return; }
            Toast.makeText(this, asDraft ? "Draft saved" : "Listing published", Toast.LENGTH_LONG).show(); finish();
        });
    }

    private void retainGalleryImage(Uri source) {
        File directory = new File(getFilesDir(), "listing-images");
        if (!directory.isDirectory()) directory.mkdirs();
        File target = new File(directory, "gallery-" + UUID.randomUUID() + ".jpg");
        try (InputStream input = getContentResolver().openInputStream(source); FileOutputStream output = new FileOutputStream(target)) {
            if (input == null) throw new IOException("Image cannot be read");
            byte[] buffer = new byte[8192]; int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            selectedImageUri = FileProvider.getUriForFile(this, getPackageName() + ".files", target);
            draft.imageUri.setValue(selectedImageUri.toString());
        } catch (IOException | SecurityException error) {
            Toast.makeText(this, "Unable to keep that photo. Choose another image.", Toast.LENGTH_SHORT).show();
        }
    }

    private static class SimpleTextWatcher implements android.text.TextWatcher {
        interface Listener { void changed(String value); }
        private final Listener listener; SimpleTextWatcher(Listener listener) { this.listener = listener; }
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        public void onTextChanged(CharSequence s, int start, int before, int count) { listener.changed(s == null ? "" : s.toString()); }
        public void afterTextChanged(android.text.Editable s) {}
    }
}
