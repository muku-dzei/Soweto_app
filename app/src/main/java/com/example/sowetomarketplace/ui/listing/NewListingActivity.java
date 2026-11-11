package com.example.sowetomarketplace.ui.listing;

import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;
import coil.Coil;
import coil.request.ImageRequest;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.auth.RoleGuard;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.CategoryEntity;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class NewListingActivity extends AppCompatActivity {
    public static final String EXTRA_PRODUCT_ID = "product_id";
    private static final String[] UNITS = {"piece", "kg", "bag", "litre"};
    private ListingDraftViewModel draft;
    private Uri cameraUri;
    private EditText title, description, price, stock, location, openingHour, closingHour;
    private AutoCompleteTextView category;
    private CheckBox pickup, delivery;
    private Spinner unit;
    private boolean binding;
    private final ActivityResultLauncher<String> galleryLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> { if (uri != null) retainGalleryImage(uri); });
    private final ActivityResultLauncher<Uri> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraUri != null) { draft.imageUri.setValue(cameraUri.toString()); showImage(); }
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!RoleGuard.requireSeller(this)) return;
        setContentView(R.layout.activity_new_listing);
        ((TextView)findViewById(R.id.textListingVisibility)).setText(
            com.example.sowetomarketplace.data.remote.RemoteConfig.enabled()
            ? "Published products are shared with other phones using this market. Drafts remain private."
            : "Local mode: this listing stays on this phone. Connect to a shared HTTPS market before creating a listing for other phones.");
        ((TextView)findViewById(R.id.buttonPublishListing)).setText(com.example.sowetomarketplace.data.remote.RemoteConfig.enabled() ? "Publish to shared market" : "Publish on this phone");
        MarketRepository.init(this);
        draft = new ViewModelProvider(this).get(ListingDraftViewModel.class);
        if (state != null) restoreDraft(state);
        title = findViewById(R.id.editListingTitle); description = findViewById(R.id.editListingDescription);
        price = findViewById(R.id.editListingPrice); stock = findViewById(R.id.editListingStock);
        category = findViewById(R.id.editListingCategory); unit = findViewById(R.id.spinnerPriceUnit);
        location = findViewById(R.id.editListingLocation);
        openingHour = findViewById(R.id.editListingOpeningHour); closingHour = findViewById(R.id.editListingClosingHour);
        pickup = findViewById(R.id.checkPickup); delivery = findViewById(R.id.checkDelivery);
        unit.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, UNITS));
        bindDraft(); installListeners();
        AppDatabase.getDatabase(this).categoryDao().all().observe(this, categories -> {
            List<String> names = new ArrayList<>();
            if (categories != null) for (CategoryEntity entry : categories) names.add(entry.name);
            category.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, names));
        });
        findViewById(R.id.buttonTakePhoto).setOnClickListener(v -> takePhoto());
        findViewById(R.id.buttonChoosePhoto).setOnClickListener(v -> galleryLauncher.launch("image/*"));
        findViewById(R.id.buttonSaveDraft).setOnClickListener(v -> save(true));
        findViewById(R.id.buttonPublishListing).setOnClickListener(v -> save(false));
        ((TextView)findViewById(R.id.textPriceGuidance)).setText("Price guidance: compare active local listings with the same unit before publishing.");
        findViewById(R.id.buttonListingBack).setOnClickListener(v -> finish());
        String id = getIntent().getStringExtra(EXTRA_PRODUCT_ID);
        if (id != null && !id.isEmpty()) {
            ((TextView)findViewById(R.id.textListingHeading)).setText("Edit listing");
            if (draft.original == null) {
                setSavingEnabled(false);
                MarketRepository.get().productById(id, product -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (product == null || !UserSession.get().getAccountId().equals(product.sellerAccountId)) {
                        Toast.makeText(this, "This listing is unavailable or belongs to another vendor.", Toast.LENGTH_LONG).show(); finish(); return;
                    }
                    draft.original = product; draft.listingId.setValue(product.id);
                    if (draft.originalRevision == null) {
                        draft.originalRevision = product.updatedAt;
                        populate(product);
                    }
                    bindDraft(); setSavingEnabled(true);
                });
            }
        }
    }

    private void installListeners() {
        watch(title, draft.title, this::suggestCategory); watch(description, draft.description, this::suggestCategory);
        watch(price, draft.price, null); watch(stock, draft.stockText, null);
        watch(location, draft.location, null); watch(openingHour, draft.openingHour, null); watch(closingHour, draft.closingHour, null);
        category.addTextChangedListener(new SimpleTextWatcher(value -> {
            if (!binding) { draft.category.setValue(value); draft.categoryOverridden = true; }
        }));
        category.setOnClickListener(v -> category.showDropDown());
        unit.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { draft.priceUnit.setValue(UNITS[position]); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        pickup.setOnCheckedChangeListener((button, checked) -> draft.pickup.setValue(checked));
        delivery.setOnCheckedChangeListener((button, checked) -> draft.delivery.setValue(checked));
    }

    private void watch(EditText view, MutableLiveData<String> value, Runnable after) {
        view.addTextChangedListener(new SimpleTextWatcher(text -> {
            if (binding) return; value.setValue(text); if (after != null) after.run();
        }));
    }
    private void suggestCategory() {
        if (draft.categoryOverridden) return;
        MarketConnectAiService.AIResult<MarketConnectAiService.ProductCategorisation> result =
                MarketConnectAiService.getInstance().service().categoriseProduct(new MarketConnectAiService.ProductDraft(
                        title.getText().toString(), description.getText().toString(), ""));
        if (result instanceof MarketConnectAiService.AIResult.Success) {
            MarketConnectAiService.ProductCategorisation data = ((MarketConnectAiService.AIResult.Success<MarketConnectAiService.ProductCategorisation>) result).data();
            if (data.category.isKnown()) {
                draft.category.setValue(data.category.label()); binding = true; category.setText(data.category.label(), false); binding = false;
                ((TextView)findViewById(R.id.textSuggestedCategory)).setText("Suggested category: " + data.category.label() + ". You can change it below.");
            }
        }
    }
    private void bindDraft() {
        binding = true;
        title.setText(draft.title.getValue()); description.setText(draft.description.getValue());
        price.setText(draft.price.getValue()); stock.setText(draft.stockText.getValue());
        category.setText(draft.category.getValue(), false); location.setText(draft.location.getValue());
        openingHour.setText(draft.openingHour.getValue()); closingHour.setText(draft.closingHour.getValue());
        pickup.setChecked(Boolean.TRUE.equals(draft.pickup.getValue())); delivery.setChecked(Boolean.TRUE.equals(draft.delivery.getValue()));
        int index = 0; for (int i = 0; i < UNITS.length; i++) if (UNITS[i].equals(draft.priceUnit.getValue())) index = i;
        unit.setSelection(index); binding = false; showImage();
    }
    private void populate(Product product) {
        draft.title.setValue(product.title); draft.description.setValue(product.description);
        draft.price.setValue(String.format(Locale.ROOT, "%.2f", product.price)); draft.stockText.setValue(String.valueOf(product.stockQuantity));
        draft.category.setValue(product.category); draft.categoryOverridden = true;
        draft.priceUnit.setValue(product.priceUnit); draft.imageUri.setValue(product.imageUrl);
        draft.pickup.setValue(product.pickupEnabled); draft.delivery.setValue(product.deliveryEnabled);
        draft.location.setValue(product.sellerLocation); draft.openingHour.setValue(String.valueOf(product.openingHour)); draft.closingHour.setValue(String.valueOf(product.closingHour));
    }

    private void save(boolean asDraft) {
        if (draft.saving) return;
        ListingValidator.Result result = new ListingValidator().validate(title.getText().toString(), price.getText().toString(), stock.getText().toString(), pickup.isChecked(), delivery.isChecked());
        if (!result.valid) { price.setError(result.message); return; }
        String selectedCategory = category.getText().toString().trim();
        if (selectedCategory.isEmpty()) { category.setError("Choose a category"); return; }
        int opens, closes;
        try { opens = Integer.parseInt(openingHour.getText().toString()); closes = Integer.parseInt(closingHour.getText().toString()); }
        catch (NumberFormatException error) { openingHour.setError("Use whole hours from 0 to 23"); return; }
        if (opens < 0 || opens > 23 || closes < 1 || closes > 24 || opens >= closes) { closingHour.setError("Closing hour must follow opening hour (up to 24)"); return; }
        String id = draft.listingId.getValue(); if (id == null || id.isEmpty()) { id = "listing-" + UUID.randomUUID(); draft.listingId.setValue(id); }
        Product old = draft.original;
        Product product = new Product(id, title.getText().toString().trim(), description.getText().toString().trim(), selectedCategory,
                result.price, old == null ? "ZMW" : old.currency, draft.imageUri.getValue() == null ? "" : draft.imageUri.getValue(),
                UserSession.get().getStoreName(), old == null ? "" : old.sellerAvatarUrl,
                old == null ? 0 : old.likes, old == null ? 0 : old.comments, old != null && old.aiTagged, opens, closes);
        product.stockQuantity = result.stock; product.isDraft = asDraft;
        product.pickupEnabled = pickup.isChecked(); product.deliveryEnabled = delivery.isChecked();
        product.priceUnit = UNITS[unit.getSelectedItemPosition()]; product.sellerLocation = location.getText().toString().trim();
        product.listingStatus = asDraft ? "DRAFT" : result.stock <= 0 ? "PAUSED" : result.stock <= 2 ? "LOW_STOCK" : "LIVE";
        if (old != null) { product.updatedAt = old.updatedAt; product.rating = old.rating; product.aspectRatioHeight = old.aspectRatioHeight; }
        draft.saving = true; setSavingEnabled(false);
        MarketRepository.get().saveOwnedProduct(product, UserSession.get().getAccountId(), draft.originalRevision, saved -> {
            draft.saving = false;
            if (isDestroyed()) return;
            setSavingEnabled(true);
            if (!saved.isSuccess()) { Toast.makeText(this, saved.message, Toast.LENGTH_LONG).show(); return; }
            Toast.makeText(this, asDraft ? "Draft saved" : "Listing published", Toast.LENGTH_LONG).show(); finish();
        });
    }
    private void setSavingEnabled(boolean enabled) {
        findViewById(R.id.buttonSaveDraft).setEnabled(enabled); findViewById(R.id.buttonPublishListing).setEnabled(enabled);
    }
    private void takePhoto() {
        try {
            File directory = new File(getFilesDir(), "listing-images");
            if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Image directory unavailable");
            cameraUri = FileProvider.getUriForFile(this, getPackageName() + ".files", File.createTempFile("listing-", ".jpg", directory));
            cameraLauncher.launch(cameraUri);
        } catch (IOException | android.content.ActivityNotFoundException error) { Toast.makeText(this, "Camera unavailable. Choose a gallery photo instead.", Toast.LENGTH_SHORT).show(); }
    }
    private void retainGalleryImage(Uri source) {
        File directory = new File(getFilesDir(), "listing-images");
        if (!directory.isDirectory() && !directory.mkdirs()) { Toast.makeText(this, "Photo storage is unavailable", Toast.LENGTH_SHORT).show(); return; }
        File target = new File(directory, "gallery-" + UUID.randomUUID() + ".jpg");
        try (InputStream input = getContentResolver().openInputStream(source); FileOutputStream output = new FileOutputStream(target)) {
            if (input == null) throw new IOException("Image cannot be read");
            byte[] buffer = new byte[8192]; int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            draft.imageUri.setValue(FileProvider.getUriForFile(this, getPackageName() + ".files", target).toString()); showImage();
        } catch (IOException | SecurityException error) { target.delete(); Toast.makeText(this, "Unable to keep that photo. Choose another image.", Toast.LENGTH_SHORT).show(); }
    }
    private void showImage() {
        ImageView preview = findViewById(R.id.imageListingPreview); String uri = draft.imageUri.getValue();
        preview.setVisibility(uri == null || uri.isEmpty() ? View.GONE : View.VISIBLE);
        if (uri != null && !uri.isEmpty()) Coil.imageLoader(this).enqueue(new ImageRequest.Builder(this).data(uri).target(preview).build());
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (draft == null) return;
        if (draft.originalRevision != null) state.putLong("originalRevision", draft.originalRevision);
        state.putString("title", draft.title.getValue()); state.putString("description", draft.description.getValue());
        state.putString("price", draft.price.getValue()); state.putString("stock", draft.stockText.getValue());
        state.putString("category", draft.category.getValue()); state.putString("unit", draft.priceUnit.getValue());
        state.putString("image", draft.imageUri.getValue()); state.putString("location", draft.location.getValue());
        state.putString("id", draft.listingId.getValue()); state.putString("opens", draft.openingHour.getValue()); state.putString("closes", draft.closingHour.getValue());
        state.putBoolean("pickup", Boolean.TRUE.equals(draft.pickup.getValue())); state.putBoolean("delivery", Boolean.TRUE.equals(draft.delivery.getValue()));
        state.putBoolean("categoryOverride", draft.categoryOverridden);
        if (cameraUri != null) state.putString("camera", cameraUri.toString());
    }
    private void restoreDraft(Bundle state) {
        if (state.containsKey("originalRevision")) draft.originalRevision = state.getLong("originalRevision");
        draft.title.setValue(state.getString("title", "")); draft.description.setValue(state.getString("description", ""));
        draft.price.setValue(state.getString("price", "")); draft.stockText.setValue(state.getString("stock", "1"));
        draft.category.setValue(state.getString("category", "Home & Decor")); draft.priceUnit.setValue(state.getString("unit", "piece"));
        draft.imageUri.setValue(state.getString("image", "")); draft.location.setValue(state.getString("location", "Soweto Market, Lusaka"));
        draft.listingId.setValue(state.getString("id", "")); draft.openingHour.setValue(state.getString("opens", "8")); draft.closingHour.setValue(state.getString("closes", "17"));
        draft.pickup.setValue(state.getBoolean("pickup", true)); draft.delivery.setValue(state.getBoolean("delivery", true));
        draft.categoryOverridden = state.getBoolean("categoryOverride", false);
        if (state.getString("camera") != null) cameraUri = Uri.parse(state.getString("camera"));
    }
    private static class SimpleTextWatcher implements TextWatcher {
        interface Listener { void changed(String value); }
        private final Listener listener;
        SimpleTextWatcher(Listener listener) { this.listener = listener; }
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        public void onTextChanged(CharSequence s, int start, int before, int count) { listener.changed(s == null ? "" : s.toString()); }
        public void afterTextChanged(Editable s) {}
    }
}
