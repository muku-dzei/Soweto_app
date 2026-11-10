package com.example.sowetomarketplace.ui.product;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import coil.Coil;
import coil.request.ImageRequest;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.local.ReviewEntity;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.example.sowetomarketplace.data.repo.CustomerRepository;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.example.sowetomarketplace.data.repo.ReviewRepository;
import com.example.sowetomarketplace.data.repo.VendorProfileRepository;
import com.example.sowetomarketplace.ui.cart.CartActivity;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class ProductDetailActivity extends AppCompatActivity {
    public static final String EXTRA_PRODUCT_ID = "product_id";
    private Product product;
    private String productId;
    private boolean fetched;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_product_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.productDetailRoot), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        findViewById(R.id.buttonDetailBack).setOnClickListener(v -> finish());
        findViewById(R.id.buttonDetailRefresh).setOnClickListener(v -> refresh());
        findViewById(R.id.buttonDetailCart).setOnClickListener(v -> {
            if (isCustomer()) startActivity(new Intent(this, CartActivity.class));
        });
        findViewById(R.id.buttonDetailAddToCart).setOnClickListener(v -> {
            if (product == null || !isCustomer() || !CartRepository.canPurchase(product)) return;
            int before = CartRepository.get().getTotalItemCount();
            CartRepository.get().addToCart(product);
            Toast.makeText(this, CartRepository.get().getTotalItemCount() > before ? "Added to cart" : "The available stock is already in your cart", Toast.LENGTH_SHORT).show();
        });
        productId = getIntent().getStringExtra(EXTRA_PRODUCT_ID);
        if (productId == null || productId.isEmpty()) { unavailable(); return; }
        ImageButton favorite = findViewById(R.id.buttonDetailFavorite);
        if (isCustomer()) {
            String accountId = UserSession.get().getAccountId();
            CustomerRepository customer = CustomerRepository.get(this);
            customer.favorites(accountId).observe(this, items -> {
                boolean saved = items != null && items.stream().anyMatch(item -> productId.equals(item.productId));
                favorite.setImageResource(saved ? R.drawable.ic_market_heart_filled : R.drawable.ic_market_heart_outline);
                favorite.setContentDescription(saved ? "Remove from favourites" : "Save to favourites");
            });
            favorite.setOnClickListener(v -> {
                if (product != null && isCustomer() && accountId.equals(UserSession.get().getAccountId())) {
                    customer.toggleFavorite(accountId, productId);
                }
            });
        }
        MarketRepository.init(this);
        MarketRepository.get().product(productId).observe(this, value -> {
            if (value != null) render(value); else if (fetched) unavailable();
        });
        androidx.lifecycle.LiveData<List<ReviewEntity>> reviewRows=ReviewRepository.get(this).reviews(productId);
        reviewRows.observe(this,this::renderReviews);
        ReviewRepository.get(this).status().observe(this,status->{if(status!=null&&!status.isEmpty())text(R.id.textDetailRating,status);else if(reviewRows.getValue()!=null)renderReviews(reviewRows.getValue());});
        refresh();
    }
    private void refresh() {
        if (productId == null || productId.isEmpty()) return;
        findViewById(R.id.buttonDetailRefresh).setEnabled(false);
        MarketRepository.get().productById(productId, value -> {
            if (isDestroyed()) return;
            fetched = true; findViewById(R.id.buttonDetailRefresh).setEnabled(true);
            if (value == null) unavailable(); else render(value);
        });
    }
    private void render(Product value) {
        if (value.isDraft && !Objects.equals(value.sellerAccountId, UserSession.get().getAccountId())) { unavailable(); return; }
        product = value;
        text(R.id.textDetailTitle, value.title); text(R.id.textDetailCategory, value.category);
        text(R.id.textDetailPrice, value.formattedPrice() + " / " + value.priceUnit);
        text(R.id.textDetailDescription, value.description == null || value.description.trim().isEmpty() ? "No description provided." : value.description);
        text(R.id.textDetailSeller, value.sellerName);
        text(R.id.textDetailLocation, value.sellerLocation == null || value.sellerLocation.isEmpty() ? "Seller location not provided" : "Location: " + value.sellerLocation);
        text(R.id.textDetailStock, CartRepository.canPurchase(value) ? value.stockQuantity + " " + value.priceUnit + (value.stockQuantity == 1 ? " available" : " units available") : "Currently unavailable · " + value.listingStatus);
        String methods = value.pickupEnabled && value.deliveryEnabled ? "Pickup and local delivery available" : value.pickupEnabled ? "Pickup available" : value.deliveryEnabled ? "Local delivery available" : "No fulfilment method available";
        text(R.id.textDetailFulfilment, methods);
        text(R.id.textDetailHours, String.format(Locale.ROOT, "Seller hours: %02d:00–%02d:00", value.openingHour, value.closingHour));
        text(R.id.textDetailVerification, "Seller verification unavailable");
        VendorProfileRepository.get(this).load(value.sellerAccountId, profile -> {
            if (isDestroyed() || product == null || !Objects.equals(value.sellerAccountId, product.sellerAccountId) || profile == null) return;
            String identity = profile.storeName == null || profile.storeName.isEmpty() ? value.sellerName : profile.storeName;
            if (profile.displayName != null && !profile.displayName.isEmpty() && !profile.displayName.equals(identity)) identity += " · " + profile.displayName;
            text(R.id.textDetailSeller, identity); text(R.id.textDetailVerification, profile.verified ? "Verified seller" : "Seller not verified");
        });
        ImageView image = findViewById(R.id.imageDetailProduct);
        image.setContentDescription("Photo of " + value.title);
        Coil.imageLoader(this).enqueue(new ImageRequest.Builder(this).data(value.imageUrl).target(image).build());
        updateActions();
    }
    private void unavailable() {
        product = null; text(R.id.textDetailTitle, "Product unavailable");
        text(R.id.textDetailDescription, "This listing may have been removed or is unavailable to this account.");
        text(R.id.textDetailStock, "Unavailable");
        text(R.id.textDetailPrice, ""); text(R.id.textDetailSeller, ""); text(R.id.textDetailCategory, "");
        text(R.id.textDetailLocation, ""); text(R.id.textDetailVerification, ""); text(R.id.textDetailFulfilment, ""); text(R.id.textDetailHours, "");
        ((ImageView)findViewById(R.id.imageDetailProduct)).setImageDrawable(null); updateActions();
    }
    private void updateActions() {
        boolean customer = isCustomer();
        TextView add = findViewById(R.id.buttonDetailAddToCart);
        boolean purchasable = CartRepository.canPurchase(product);
        add.setEnabled(customer && purchasable);
        add.setText(!customer ? "Sign in as a customer to buy"
                : purchasable ? "Add to cart" : "Currently unavailable");
        findViewById(R.id.buttonDetailCart).setVisibility(customer ? View.VISIBLE : View.GONE);
        findViewById(R.id.buttonDetailFavorite).setVisibility(customer && product != null ? View.VISIBLE : View.GONE);
    }
    private boolean isCustomer() { return UserSession.get().isAuthenticated() && UserSession.get().isCustomer(); }
    private void renderReviews(List<ReviewEntity> reviews) {
        LinearLayout rows = findViewById(R.id.detailReviewContainer); rows.removeAllViews();
        if (reviews == null || reviews.isEmpty()) { text(R.id.textDetailRating, "No reviews yet"); return; }
        double sum = 0; for (ReviewEntity review : reviews) sum += review.rating;
        text(R.id.textDetailRating, String.format(Locale.ROOT, "%.1f / 5 · %d %s", sum / reviews.size(), reviews.size(), reviews.size() == 1 ? "review" : "reviews"));
        for (ReviewEntity review : reviews) {
            TextView row = new TextView(this); row.setTextColor(getColor(R.color.blue_800)); row.setTextSize(16);
            String reviewer = review.reviewerName == null || review.reviewerName.trim().isEmpty() ? "Customer" : review.reviewerName;
            row.setText(reviewer + " · " + review.rating + " / 5\n" + (review.comment == null ? "" : review.comment) + "\n" + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(review.createdAt)));
            row.setPadding(16, 16, 16, 16); row.setBackgroundResource(R.drawable.bg_shelf_card);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.bottomMargin = 12; rows.addView(row, params);
        }
    }
    private void text(int id, String value) { ((TextView)findViewById(id)).setText(value == null ? "" : value); }
    @Override protected void onResume() { super.onResume(); if (product != null) render(product); else if (findViewById(R.id.buttonDetailAddToCart) != null) updateActions(); }
}
