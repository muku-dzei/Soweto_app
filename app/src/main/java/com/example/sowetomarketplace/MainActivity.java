package com.example.sowetomarketplace;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ImageButton;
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
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import coil.Coil;
import coil.ImageLoader;
import coil.request.ImageRequest;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.local.FavoriteEntity;
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.example.sowetomarketplace.data.repo.CustomerRepository;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.example.sowetomarketplace.ui.cart.CartActivity;
import com.example.sowetomarketplace.ui.guide.MarketGuideActivity;
import com.example.sowetomarketplace.ui.orders.OrderHistoryActivity;


import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    public static final String EXTRA_SHOW_TRENDS = "show_market_trends";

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
    private String searchQuery = "";

    private TextView tvGreetingTime;
    private TextView tvUserBadge;
    private TextView tvUserName;
    private View layoutSellerDashboard;
    private View layoutCustomerView;
    private TextView tvSectionTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (UserSession.get().isAuthenticated() && UserSession.get().isAdmin()) { startActivity(new Intent(this, com.example.sowetomarketplace.ui.admin.AdminActivity.class));finish();return; }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        MarketRepository.init(getApplicationContext());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        ((TextView)findViewById(R.id.catalogModeNotice)).setText(
            com.example.sowetomarketplace.data.remote.RemoteConfig.enabled()
            ? "Shared market · published products can be seen on other phones using this server."
            : "Sample catalog · local mode saves on this phone only. Connect to a shared market to share listings.");
        setupUserInterfaceForRole();

        RecyclerView recyclerView = findViewById(R.id.productList);
        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new ProductAdapter(Coil.imageLoader(getApplicationContext()));
        recyclerView.setAdapter(adapter);
        UserSession session = UserSession.get();
        if (session.isAuthenticated() && session.isCustomer()) {
            CustomerRepository.get(this).favorites(session.getAccountId()).observe(this, adapter::updateFavorites);
        }

        findViewById(R.id.category_all).setOnClickListener(v -> setCategory("All"));
        findViewById(R.id.category_new_in).setOnClickListener(v -> setCategory("NEW IN"));
        findViewById(R.id.category_sale).setOnClickListener(v -> setCategory("SALE"));
        findViewById(R.id.category_clothing).setOnClickListener(v -> setCategory("CLOTHING"));
        findViewById(R.id.category_home).setOnClickListener(v -> setCategory("Home & Decor"));
        findViewById(R.id.category_food).setOnClickListener(v -> setCategory("Food"));
        findViewById(R.id.category_games).setOnClickListener(v -> setCategory("Games"));
        findViewById(R.id.category_electronics).setOnClickListener(v -> setCategory("Electronics"));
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
            profileAvatar.setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        }

        View cartBar = findViewById(R.id.cardBottomCartBar);
        cartBar.setVisibility(session.isSeller() ? View.GONE : View.VISIBLE);
        findViewById(R.id.btnBottomCartBar).setOnClickListener(v -> startActivity(new Intent(this, CartActivity.class)));
        TextView cartCount = findViewById(R.id.tvBottomCartCount);
        TextView cartTotal = findViewById(R.id.tvBottomCartTotal);
        CartRepository.get().getCartItems().observe(this, items -> {
            CartRepository cart = CartRepository.get();
            int count = cart.getTotalItemCount();
            cartCount.setText(String.format(Locale.getDefault(), "Cart (%d)", count));
            cartTotal.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
            cartTotal.setText(String.format(Locale.getDefault(), "Estimated total · ZMW %,.2f", cart.getTotalAmount()));
        });

        findViewById(R.id.btnOpenMarketGuide).setOnClickListener(v -> openMarketGuide());

        View btnAddListing = findViewById(R.id.btnAddListing);
        if (btnAddListing != null) {
            btnAddListing.setOnClickListener(v -> startActivity(new Intent(this,
                    com.example.sowetomarketplace.ui.listing.NewListingActivity.class)));
        }

        findViewById(R.id.btnVendorDashboardOrders).setOnClickListener(v ->
                startActivity(new Intent(this, OrderHistoryActivity.class)));
        findViewById(R.id.btnVendorDashboardInventory).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        boolean isSeller = UserSession.get().isSeller();
        bottomNav.getMenu().findItem(R.id.tab_sell).setVisible(isSeller);
        bottomNav.getMenu().findItem(R.id.tab_profile).setTitle(isSeller ? "My Store" : "Profile");
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.tab_feed) {
                selectedCategory = "All";
                updateCategoryChips();
                loadDataForCurrentRole();
                return true;
            }
            if (id == R.id.tab_trends) {
                tvSectionTitle.setText("Trending across the marketplace");
                layoutSellerDashboard.setVisibility(View.GONE);
                layoutCustomerView.setVisibility(View.GONE);
                showProducts(MarketRepository.get().trends());
                return true;
            }
            if (id == R.id.tab_sell) {
                if (UserSession.get().isSeller()) startActivity(new Intent(this, com.example.sowetomarketplace.ui.listing.NewListingActivity.class));
                return true;
            }
            if (id == R.id.tab_ask) {
                openMarketGuide();
                return false;
            }
            if (id == R.id.tab_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
                return false;
            }
            return false;
        });

        loadDataForCurrentRole();
        if (getIntent().getBooleanExtra(EXTRA_SHOW_TRENDS, false)) bottomNav.setSelectedItemId(R.id.tab_trends);
        if (UserSession.get().isSeller()) {
            MarketRepository.get().sellerProductsForAccount(UserSession.get().getAccountId()).observe(this,
                mine -> ((TextView)findViewById(R.id.textVendorListingCount)).setText(String.valueOf(mine==null?0:mine.size())));
            new com.example.sowetomarketplace.data.insights.MarketInsightsRepository(this).vendorSummary(UserSession.get().getAccountId()).observe(this, summary -> {
                ((TextView)findViewById(R.id.textVendorCompletedItems)).setText(String.valueOf(summary.completedItemCount));
                ((TextView)findViewById(R.id.textVendorRevenue)).setText(String.format(Locale.ROOT,"ZMW %.2f",summary.revenueMinor/100d));
            });
            com.example.sowetomarketplace.data.local.AppDatabase.getDatabase(this).reviewDao().byVendor(UserSession.get().getAccountId()).observe(this, reviews -> {
                StringBuilder text=new StringBuilder();if(reviews!=null)for(com.example.sowetomarketplace.data.local.ReviewEntity review:reviews)text.append(review.reviewerName).append(" · ").append(review.rating).append("/5\n").append(review.comment).append("\n\n");
                ((TextView)findViewById(R.id.tvCustomerReviewsText)).setText(text.length()==0?"No completed-purchase reviews yet.":text.toString());
            });
        }
        com.example.sowetomarketplace.data.remote.RemoteSync.status().observe(this, value -> {
            if (com.example.sowetomarketplace.data.remote.RemoteConfig.enabled() && value != null
                    && !value.isEmpty() && !"Shared market is up to date".equals(value)) {
                ((TextView) findViewById(R.id.tvTimeContext)).setText(value);
            } else {
                ((TextView) findViewById(R.id.tvTimeContext)).setText("Find local products and sellers that fit your budget.");
            }
        });
    }
    private void openMarketGuide() {
        startActivity(new Intent(this, MarketGuideActivity.class));
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        nav.setSelectedItemId(intent.getBooleanExtra(EXTRA_SHOW_TRENDS, false) ? R.id.tab_trends : R.id.tab_feed);
    }

    @Override protected void onResume() { super.onResume(); if (!UserSession.get().isAdmin()) com.example.sowetomarketplace.data.remote.RemoteSync.refresh(); }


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
            tvUserBadge.setVisibility(View.VISIBLE);
            tvUserName.setText(session.getStoreName());
            layoutSellerDashboard.setVisibility(View.VISIBLE);
            layoutCustomerView.setVisibility(View.GONE);
            tvSectionTitle.setText("Marketplace products · all sellers");
        } else {
            tvUserBadge.setVisibility(View.GONE);
            tvUserName.setText(session.getUserName());
            layoutSellerDashboard.setVisibility(View.GONE);
            layoutCustomerView.setVisibility(View.VISIBLE);
            tvSectionTitle.setText("Marketplace products · open sellers first");
        }
    }

    private void loadDataForCurrentRole() {
        setupUserInterfaceForRole();
        showProducts(MarketRepository.get().feed());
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
        setCategoryChip(R.id.category_games, "Games".equals(selectedCategory));
        setCategoryChip(R.id.category_electronics, "Electronics".equals(selectedCategory));
        setCategoryChip(R.id.category_all, "All".equals(selectedCategory));
        setCategoryChip(R.id.category_new_in, "NEW IN".equals(selectedCategory));
        setCategoryChip(R.id.category_sale, "SALE".equals(selectedCategory));
        setCategoryChip(R.id.category_clothing, "CLOTHING".equals(selectedCategory));
        setCategoryChip(R.id.category_home, "Home & Decor".equals(selectedCategory));
        setCategoryChip(R.id.category_food, "Food".equals(selectedCategory));
        setCategoryChip(R.id.category_jewelry, "JEWELRY".equals(selectedCategory));
    }

    private void filterProductsByQuery(String query) {
        searchQuery = query.toLowerCase(Locale.ROOT).trim();
        applyCategoryFilter();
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
            boolean categoryMatches = "All".equals(selectedCategory)
                || (product.category != null && product.category.equalsIgnoreCase(selectedCategory));
            if (!categoryMatches && ("CLOTHING".equals(selectedCategory) || "Home & Decor".equals(selectedCategory) || "Food".equals(selectedCategory))) {
                MarketConnectAiService.ProductCategory category = MarketConnectAiService.ProductCategory.parse(product.category);
                if (!category.isKnown()) {
                    MarketConnectAiService.AIResult<MarketConnectAiService.ProductCategorisation> guess = MarketConnectAiService.getInstance()
                        .service().categoriseProduct(new MarketConnectAiService.ProductDraft(product.title, product.description, ""));
                    if (guess instanceof MarketConnectAiService.AIResult.Success) category =
                        ((MarketConnectAiService.AIResult.Success<MarketConnectAiService.ProductCategorisation>) guess).data().category;
                }
                categoryMatches = ("CLOTHING".equals(selectedCategory) && category == MarketConnectAiService.ProductCategory.CLOTHING)
                    || ("Home & Decor".equals(selectedCategory) && category == MarketConnectAiService.ProductCategory.HOME_DECOR)
                    || ("Food".equals(selectedCategory) && category.isFood());
            }
            String searchable = (product.title + " " + product.description + " " + product.category + " " + product.sellerName).toLowerCase(Locale.ROOT);
            if (categoryMatches && (searchQuery.isEmpty() || searchable.contains(searchQuery))) filtered.add(product);
        }
        if (adapter != null) adapter.updateList(filtered);
    }

    private static class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ViewHolder> {

        private final List<Product> items = new ArrayList<>();
        private final ImageLoader imageLoader;
        private Set<String> favorites = new HashSet<>();

        void updateFavorites(List<FavoriteEntity> saved) {
            Set<String> next = new HashSet<>();
            if (saved != null) for (FavoriteEntity favorite : saved) next.add(favorite.productId);
            Set<String> previous = favorites;
            favorites = next;
            for (int i = 0; i < items.size(); i++) {
                String id = items.get(i).id;
                if (previous.contains(id) != next.contains(id)) notifyItemChanged(i);
            }
        }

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
                            && oldProduct.closingHour == newProduct.closingHour
                            && oldProduct.stockQuantity == newProduct.stockQuantity
                            && oldProduct.isDraft == newProduct.isDraft
                            && Objects.equals(oldProduct.listingStatus,newProduct.listingStatus)
                            && Objects.equals(oldProduct.priceUnit,newProduct.priceUnit)
                            && Objects.equals(oldProduct.sellerAccountId,newProduct.sellerAccountId)
                            && Objects.equals(oldProduct.sellerLocation,newProduct.sellerLocation)
                            && oldProduct.pickupEnabled == newProduct.pickupEnabled
                            && oldProduct.deliveryEnabled == newProduct.deliveryEnabled;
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
            View.OnClickListener detail = v -> { Intent intent=new Intent(v.getContext(),com.example.sowetomarketplace.ui.product.ProductDetailActivity.class);intent.putExtra("product_id",product.id);v.getContext().startActivity(intent); };
            holder.itemView.setOnClickListener(detail);holder.productImage.setOnClickListener(detail);holder.titleText.setOnClickListener(detail);
            holder.titleText.setText(product.title);
            holder.descriptionText.setText(product.description);
            holder.categoryText.setText(category);
            holder.priceText.setText(product.formattedPrice());
            holder.sellerText.setText(product.sellerName);
            holder.likesText.setText(String.valueOf(product.likes));
            holder.commentsText.setText(String.valueOf(product.comments));
            UserSession session = UserSession.get();
            boolean showFavorite = session.isAuthenticated() && session.isCustomer();
            holder.favorite.setVisibility(showFavorite ? View.VISIBLE : View.GONE);
            boolean saved = favorites.contains(product.id);
            holder.favorite.setImageResource(saved ? R.drawable.ic_market_heart_filled : R.drawable.ic_market_heart_outline);
            holder.favorite.setContentDescription((saved ? "Remove from favourites: " : "Save to favourites: ") + product.title);
            holder.favorite.setOnClickListener(v -> {
                if (session.isAuthenticated() && session.isCustomer()) {
                    CustomerRepository.get(v.getContext()).toggleFavorite(session.getAccountId(), product.id);
                }
            });
            holder.categoryText.setVisibility(session.isSeller() ? View.VISIBLE : View.GONE);
            holder.availabilityText.setVisibility(session.isSeller() ? View.VISIBLE : View.GONE);
            boolean purchasable = CartRepository.canPurchase(product);
            holder.availabilityText.setText(purchasable
                    ? "In stock · " + product.stockQuantity + " " + product.priceUnit + " available"
                    : "Currently unavailable");

            if (holder.tvOperatingHours != null) {
                holder.tvOperatingHours.setText(product.operatingHoursText());
            }

            if (holder.btnBuy != null) {
                holder.btnBuy.setVisibility(UserSession.get().isSeller() ? View.GONE : View.VISIBLE);
                holder.btnBuy.setEnabled(purchasable);
                holder.btnBuy.setText(purchasable ? "Add to cart" : "Unavailable");
                holder.btnBuy.setOnClickListener(v -> {
                    CartRepository cart = CartRepository.get();
                    int before = cart.getTotalItemCount();
                    cart.addToCart(product);
                    Toast.makeText(v.getContext(), cart.getTotalItemCount() > before
                            ? "Added to cart" : "No more units available to add", Toast.LENGTH_SHORT).show();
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
                    : 0xFFF3E6CF;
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
            final ImageButton favorite;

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
                favorite = itemView.findViewById(R.id.buttonFavoriteProduct);

                likesText.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_heart, 0, 0, 0);
                commentsText.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_comment, 0, 0, 0);
            }
        }
    }
}
