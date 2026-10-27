package com.example.sowetomarketplace;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import coil.Coil;
import coil.ImageLoader;
import coil.request.ImageRequest;

import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.example.sowetomarketplace.ui.AddProductDialog;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class MainActivity extends AppCompatActivity {

    private final List<Product> allProducts = new ArrayList<>();
    private final Observer<List<Product>> productObserver = products -> {
        allProducts.clear();
        if (products != null) {
            allProducts.addAll(products);
        }
        applyCategoryFilter();
    };
    private ProductAdapter adapter;
    private LiveData<List<Product>> activeSource;
    private String selectedCategory = "All";

    private TextView tvGreetingTime;
    private TextView tvUserBadge;
    private TextView tvUserName;
    private View layoutSellerDashboard;
    private View layoutCustomerView;
    private TextView tvSectionTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        MarketRepository.init(getApplicationContext());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        setupUserInterfaceForRole();

        RecyclerView recyclerView = findViewById(R.id.productList);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductAdapter(Coil.imageLoader(getApplicationContext()));
        recyclerView.setAdapter(adapter);

        findViewById(R.id.category_all).setOnClickListener(v -> setCategory("All"));
        findViewById(R.id.category_new_in).setOnClickListener(v -> setCategory("NEW IN"));
        findViewById(R.id.category_sale).setOnClickListener(v -> setCategory("SALE"));
        findViewById(R.id.category_clothing).setOnClickListener(v -> setCategory("CLOTHING"));
        findViewById(R.id.category_jewelry).setOnClickListener(v -> setCategory("JEWELRY"));

        com.google.android.material.textfield.TextInputEditText etSearchBox = findViewById(R.id.etSearchBox);
        if (etSearchBox != null) {
            etSearchBox.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterProductsByQuery(s != null ? s.toString() : "");
                }

                @Override
                public void afterTextChanged(android.text.Editable s) {}
            });
        }

        ImageView profileAvatar = findViewById(R.id.imgProfileAvatar);
        if (profileAvatar != null) {
            profileAvatar.setOnClickListener(v -> showProfileDialog());
        }

        View fabCart = findViewById(R.id.fabCart);
        if (fabCart != null) {
            fabCart.setOnClickListener(v -> startActivity(new Intent(this, CartActivity.class)));
        }

        View cardBottomCartBar = findViewById(R.id.cardBottomCartBar);
        View btnBottomCartBar = findViewById(R.id.btnBottomCartBar);
        if (btnBottomCartBar != null) {
            btnBottomCartBar.setOnClickListener(v -> startActivity(new Intent(this, CartActivity.class)));
        }

        TextView tvBottomCartCount = findViewById(R.id.tvBottomCartCount);
        TextView tvBottomCartTotal = findViewById(R.id.tvBottomCartTotal);
        com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton fabCartBtn = (com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton) fabCart;

        CartRepository.get().getCartItems().observe(this, cartItems -> {
            int totalCount = CartRepository.get().getTotalItemCount();
            double totalAmount = CartRepository.get().getTotalAmount();

            if (fabCartBtn != null) {
                fabCartBtn.setText(String.format(Locale.getDefault(), "🛒 Cart (%d)", totalCount));
            }

            if (cardBottomCartBar != null) {
                if (totalCount > 0) {
                    cardBottomCartBar.setVisibility(View.VISIBLE);
                    if (tvBottomCartCount != null) {
                        tvBottomCartCount.setText(totalCount + (totalCount == 1 ? " Item in Cart" : " Items in Cart"));
                    }
                    if (tvBottomCartTotal != null) {
                        tvBottomCartTotal.setText(String.format(Locale.getDefault(), "ZMW %,.2f", totalAmount));
                    }
                } else {
                    cardBottomCartBar.setVisibility(View.GONE);
                }
            }
        });

        View btnAddListing = findViewById(R.id.btnAddListing);
        if (btnAddListing != null) {
            btnAddListing.setOnClickListener(v ->
                    Toast.makeText(this, "New listing creation form coming soon!", Toast.LENGTH_SHORT).show()
            );
        }

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.tab_feed) {
                selectedCategory = "All";
                updateCategoryChips();
                loadDataForCurrentRole();
                return true;
            }
            if (id == R.id.tab_discover) {
                showProducts(MarketRepository.get().discover());
                return true;
            }
            if (id == R.id.tab_sell) {
                new AddProductDialog().show(getSupportFragmentManager(), "AddProductDialog");
                return true;
            }
            if (id == R.id.tab_sell) {
                if (UserSession.get().isSeller()) {
                    Toast.makeText(this, "Seller Inventory Manager", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Upgrade to Seller Account to post items", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
            if (id == R.id.tab_profile) {
                startActivity(new android.content.Intent(this, ProfileActivity.class));
                return true;
            }
            if (id == R.id.tab_profile) {
                showProfileDialog();
                return true;
            }
            return false;
        });

        loadDataForCurrentRole();
    }

    private void initViews() {
        tvGreetingTime = findViewById(R.id.tvGreetingTime);
        tvUserBadge = findViewById(R.id.tvUserBadge);
        tvUserName = findViewById(R.id.tvUserName);
        layoutSellerDashboard = findViewById(R.id.layoutSellerDashboard);
        layoutCustomerView = findViewById(R.id.layoutCustomerView);
        tvSectionTitle = findViewById(R.id.tvSectionTitle);
    }

    private String getTimeBasedGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour >= 5 && hour < 12) {
            return "Good morning,";
        } else if (hour >= 12 && hour < 18) {
            return "Good afternoon,";
        } else {
            return "Good evening,";
        }
    }

    private void setupUserInterfaceForRole() {
        UserSession session = UserSession.get();
        tvGreetingTime.setText(getTimeBasedGreeting());

        if (session.isSeller()) {
            tvUserBadge.setText("SELLER");
            tvUserName.setText(session.getStoreName());
            layoutSellerDashboard.setVisibility(View.VISIBLE);
            layoutCustomerView.setVisibility(View.GONE);
            tvSectionTitle.setText("My Store Products & Inventory");
        } else if (session.isAdmin()) {
            tvUserBadge.setText("ADMIN");
            tvUserName.setText("System Admin Portal");
            layoutSellerDashboard.setVisibility(View.VISIBLE);
            layoutCustomerView.setVisibility(View.GONE);
            tvSectionTitle.setText("All Platform Listings & Governance");
        } else {
            tvUserBadge.setText("CUSTOMER");
            tvUserName.setText(session.getUserName());
            layoutSellerDashboard.setVisibility(View.GONE);
            layoutCustomerView.setVisibility(View.VISIBLE);
            tvSectionTitle.setText("Trending Marketplace Products • Open Now First");
        }
    }

    private void loadDataForCurrentRole() {
        UserSession session = UserSession.get();
        if (session.isSeller()) {
            showProducts(MarketRepository.get().sellerProducts(session.getStoreName()));
        } else {
            showProducts(MarketRepository.get().feed());
        }
    }

    private void showProducts(LiveData<List<Product>> source) {
        if (activeSource != null) {
            activeSource.removeObserver(productObserver);
        }
        activeSource = source;
        activeSource.observe(this, productObserver);
    }

    private void setCategory(String category) {
        selectedCategory = category;
        updateCategoryChips();
        applyCategoryFilter();
    }

    private void updateCategoryChips() {
        setCategoryChip(R.id.category_all, "All".equals(selectedCategory));
        setCategoryChip(R.id.category_new_in, "NEW IN".equals(selectedCategory));
        setCategoryChip(R.id.category_sale, "SALE".equals(selectedCategory));
        setCategoryChip(R.id.category_clothing, "CLOTHING".equals(selectedCategory));
        setCategoryChip(R.id.category_jewelry, "JEWELRY".equals(selectedCategory));
    }

    private boolean notificationsEnabled = true;

    private void showProfileDialog() {
        android.widget.Switch notificationSwitch = new android.widget.Switch(this);
        notificationSwitch.setText("Enable Push Notifications");
        notificationSwitch.setChecked(notificationsEnabled);
        notificationSwitch.setPadding(32, 32, 32, 32);
        notificationSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            notificationsEnabled = isChecked;
            Toast.makeText(this, isChecked ? "Push notifications enabled" : "Push notifications disabled", Toast.LENGTH_SHORT).show();
        });

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("👤 User Profile & Notifications")
                .setMessage("Signed in as: " + UserSession.get().getUserName() + "\nRole: " + UserSession.get().getRole() + "\n\nManage your push notification access:")
                .setView(notificationSwitch)
                .setPositiveButton("Done", (dialog, which) -> dialog.dismiss())
                .setNeutralButton("Switch Account / Login", (dialog, which) -> openLoginActivity())
                .show();
    }

    private void filterProductsByQuery(String query) {
        List<Product> filtered = new ArrayList<>();
        String q = query.toLowerCase(Locale.getDefault()).trim();
        for (Product p : allProducts) {
            if (q.isEmpty()
                    || (p.title != null && p.title.toLowerCase(Locale.getDefault()).contains(q))
                    || (p.description != null && p.description.toLowerCase(Locale.getDefault()).contains(q))
                    || (p.category != null && p.category.toLowerCase(Locale.getDefault()).contains(q))
                    || (p.sellerName != null && p.sellerName.toLowerCase(Locale.getDefault()).contains(q))) {
                filtered.add(p);
            }
        }
        if (adapter != null) {
            adapter.updateList(filtered);
        }
    }

    private void openLoginActivity() {
        Intent intent = new Intent(this, com.example.sowetomarketplace.ui.login.LoginActivity.class);
        startActivity(intent);
    }

    private void setCategoryChip(int viewId, boolean selected) {
        View chip = findViewById(viewId);
        if (chip != null) {
            chip.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
        }
    }

    private void applyCategoryFilter() {
        List<Product> filtered = new ArrayList<>();
        for (Product product : allProducts) {
            if ("All".equals(selectedCategory)
                    || (product.category != null
                    && product.category.toLowerCase(Locale.ROOT)
                    .contains(selectedCategory.toLowerCase(Locale.ROOT)))) {
                filtered.add(product);
            }
        }
        adapter.updateList(filtered);
    }

    private static class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ViewHolder> {

        private final List<Product> items = new ArrayList<>();
        private final ImageLoader imageLoader;

        ProductAdapter(ImageLoader imageLoader) {
            this.imageLoader = imageLoader;
        }

        public void updateList(List<Product> products) {
            List<Product> updated = products == null
                    ? new ArrayList<>()
                    : new ArrayList<>(products);
            DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return items.size();
                }

                @Override
                public int getNewListSize() {
                    return updated.size();
                }

                @Override
                public boolean areItemsTheSame(int oldPosition, int newPosition) {
                    return Objects.equals(items.get(oldPosition).id, updated.get(newPosition).id);
                }

                @Override
                public boolean areContentsTheSame(int oldPosition, int newPosition) {
                    Product oldProduct = items.get(oldPosition);
                    Product newProduct = updated.get(newPosition);
                    return Objects.equals(oldProduct.title, newProduct.title)
                            && Objects.equals(oldProduct.description, newProduct.description)
                            && Objects.equals(oldProduct.category, newProduct.category)
                            && Double.compare(oldProduct.price, newProduct.price) == 0
                            && Objects.equals(oldProduct.currency, newProduct.currency)
                            && Objects.equals(oldProduct.imageUrl, newProduct.imageUrl)
                            && Objects.equals(oldProduct.sellerName, newProduct.sellerName)
                            && oldProduct.likes == newProduct.likes
                            && oldProduct.comments == newProduct.comments
                            && oldProduct.aiTagged == newProduct.aiTagged
                            && oldProduct.openingHour == newProduct.openingHour
                            && oldProduct.closingHour == newProduct.closingHour;
                }
            });
            items.clear();
            items.addAll(updated);
            diff.dispatchUpdatesTo(this);
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_product_card, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Product product = items.get(position);
            String category = Objects.requireNonNullElse(product.category, "");
            holder.titleText.setText(product.title);
            holder.descriptionText.setText(product.description);
            holder.categoryText.setText(category);
            holder.priceText.setText(product.formattedPrice());
            holder.sellerText.setText(product.sellerName);
            holder.likesText.setText(String.valueOf(product.likes));
            holder.commentsText.setText(String.valueOf(product.comments));
            holder.aiBadge.setVisibility(product.aiTagged ? View.VISIBLE : View.GONE);
            holder.availabilityText.setText("Local seller");

            if (holder.tvOperatingHours != null) {
                holder.tvOperatingHours.setText(product.operatingHoursText());
            }

            if (holder.btnBuy != null) {
                holder.btnBuy.setOnClickListener(v -> {
                    CartRepository.get().addToCart(product);
                    Toast.makeText(v.getContext(), "Added \"" + product.title + "\" to cart!", Toast.LENGTH_SHORT).show();
                });
            }

            holder.productImage.setBackground(createBackground(category));

            ImageRequest request = new ImageRequest.Builder(holder.productImage.getContext())
                    .data(product.imageUrl)
                    .target(holder.productImage)
                    .placeholder(createBackground(category))
                    .error(createBackground(category))
                    .crossfade(true)
                    .build();
            imageLoader.enqueue(request);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private GradientDrawable createBackground(String category) {
            int color = category != null && category.contains("Food") ? 0xFFFDE68A
                    : category != null && category.contains("Fashion") ? 0xFFDDEAFE
                    : category != null && category.contains("Decor") ? 0xFFF5D0FE
                    : 0xFFDBEAFE;
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(0f);
            gd.setColor(color);
            return gd;
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final ImageView productImage;
            final TextView categoryText;
            final TextView titleText;
            final TextView descriptionText;
            final TextView priceText;
            final TextView sellerText;
            final TextView likesText;
            final TextView commentsText;
            final TextView aiBadge;
            final TextView availabilityText;
            final TextView tvOperatingHours;
            final MaterialButton btnBuy;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                productImage = itemView.findViewById(R.id.productImage);
                categoryText = itemView.findViewById(R.id.categoryText);
                titleText = itemView.findViewById(R.id.titleText);
                descriptionText = itemView.findViewById(R.id.descriptionText);
                priceText = itemView.findViewById(R.id.priceText);
                sellerText = itemView.findViewById(R.id.sellerText);
                likesText = itemView.findViewById(R.id.likesText);
                commentsText = itemView.findViewById(R.id.commentsText);
                aiBadge = itemView.findViewById(R.id.aiBadge);
                availabilityText = itemView.findViewById(R.id.availabilityText);
                tvOperatingHours = itemView.findViewById(R.id.tvOperatingHours);
                btnBuy = itemView.findViewById(R.id.btnBuy);

                likesText.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_heart, 0, 0, 0);
                commentsText.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_comment, 0, 0, 0);
            }
        }
    }
}
