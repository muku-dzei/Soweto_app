package com.example.sowetomarketplace.ui;

import android.app.Dialog;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.ProductEntity;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.UUID;

import coil.Coil;
import coil.request.ImageRequest;

public class AddProductDialog extends BottomSheetDialogFragment {

    private ImageView imgProductPreview;
    private Button btnCapturePhoto;
    private Button btnPickGallery;
    private EditText inputTitle;
    private EditText inputPrice;
    private Spinner spinnerCategory;
    private EditText inputDescription;
    private Button btnSubmit;

    private Uri selectedImageUri = null;
    private Uri cameraImageUri = null;

    private ActivityResultLauncher<String> galleryLauncher;
    private ActivityResultLauncher<Uri> cameraLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        selectedImageUri = uri;
                        loadPreview(uri.toString());
                    }
                }
        );

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (success && cameraImageUri != null) {
                        selectedImageUri = cameraImageUri;
                        loadPreview(cameraImageUri.toString());
                    }
                }
        );
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_product, null);
        dialog.setContentView(view);

        imgProductPreview = view.findViewById(R.id.imgProductPreview);
        btnCapturePhoto = view.findViewById(R.id.btnCapturePhoto);
        btnPickGallery = view.findViewById(R.id.btnPickGallery);
        inputTitle = view.findViewById(R.id.inputTitle);
        inputPrice = view.findViewById(R.id.inputPrice);
        spinnerCategory = view.findViewById(R.id.spinnerCategory);
        inputDescription = view.findViewById(R.id.inputDescription);
        btnSubmit = view.findViewById(R.id.btnSubmit);

        // Setup category spinner
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(requireContext(),
                R.array.product_categories, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(adapter);

        btnPickGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));

        btnCapturePhoto.setOnClickListener(v -> {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.TITLE, "New Product Photo");
            values.put(MediaStore.Images.Media.DESCRIPTION, "Captured from camera for listing");
            cameraImageUri = requireContext().getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
            );
            if (cameraImageUri != null) {
                cameraLauncher.launch(cameraImageUri);
            } else {
                Toast.makeText(requireContext(), "Unable to create camera file", Toast.LENGTH_SHORT).show();
            }
        });

        btnSubmit.setOnClickListener(v -> saveProduct());

        return dialog;
    }

    private void loadPreview(String data) {
        try {
            Coil.imageLoader(requireContext()).enqueue(new ImageRequest.Builder(requireContext())
                    .data(data)
                    .target(imgProductPreview)
                    .build());
        } catch (Exception e) {
            // fallback
        }
    }

    private void saveProduct() {
        String title = inputTitle.getText().toString().trim();
        String priceStr = inputPrice.getText().toString().trim();
        String category = spinnerCategory.getSelectedItem().toString();
        String description = inputDescription.getText().toString().trim();

        if (title.isEmpty() || priceStr.isEmpty() || description.isEmpty()) {
            Toast.makeText(requireContext(), "Please fill in all required fields", Toast.LENGTH_SHORT).show();
            return;
        }

        double price;
        try {
            price = Double.parseDouble(priceStr);
        } catch (NumberFormatException e) {
            Toast.makeText(requireContext(), "Invalid price format", Toast.LENGTH_SHORT).show();
            return;
        }

        String imageUrl = selectedImageUri != null ? selectedImageUri.toString()
                : "https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=1200";

        String id = "p_" + UUID.randomUUID().toString().substring(0, 8);
        ProductEntity newProduct = new ProductEntity(
                id,
                title,
                description,
                category,
                price,
                "ZMW",
                imageUrl,
                "Soweto Vendor",
                null,
                0,
                0,
                true
        );

        AppDatabase.databaseWriteExecutor.execute(() -> {
            AppDatabase.getDatabase(requireContext()).productDao().insert(newProduct);
            requireActivity().runOnUiThread(() -> {
                Toast.makeText(requireContext(), "Item listed successfully!", Toast.LENGTH_SHORT).show();
                dismiss();
            });
        });
    }
}
