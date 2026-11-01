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
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.example.sowetomarketplace.ui.AddProductDialog;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.example.sowetomarketplace.ui.cart.CartActivity;
import com.google.android.material.bottomsheet.BottomSheetDialog;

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
        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new ProductAdapter(Coil.imageLoader(getApplicationContext()));
        recyclerView.setAdapter(adapter);

        findViewById(R.id.category_all).setOnClickListener(v -> setCategory("All"));
        findViewById(R.id.category_new_in).setOnClickListener(v -> setCategory("NEW IN"));
        findViewById(R.id.category_sale).setOnClickListener(v -> setCategory("SALE"));
        findViewById(R.id.category_clothing).setOnClickListener(v -> setCategory("CLOTHING"));
        findViewById(R.id.category_home).setOnClickListener(v -> setCategory("Home & Decor"));
        findViewById(R.id.category_food).setOnClickListener(v -> setCategory("Food"));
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
                    new AddProductDialog().show(getSupportFragmentManager(), "AddProductDialog")
            );
        }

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
                showProducts(MarketRepository.get().trends());
                return true;
            }
            if (id == R.id.tab_sell) {
                if (UserSession.get().isSeller()) startActivity(new Intent(this, com.example.sowetomarketplace.ui.listing.NewListingActivity.class));
                return true;
            }
            if (id == R.id.tab_ask) {
                showAskAiBottomSheet();
                return true;
            }
            if (id == R.id.tab_profile) {
                startActivity(new android.content.Intent(this, ProfileActivity.class));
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
        setCategoryChip(R.id.category_home, "Home & Decor".equals(selectedCategory));
        setCategoryChip(R.id.category_food, "Food".equals(selectedCategory));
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

    private void showSellBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_sheet_sell, null);
        dialog.setContentView(sheetView);

        EditText editTitle = sheetView.findViewById(R.id.editTitle);
        EditText editDescription = sheetView.findViewById(R.id.editDescription);
        EditText editPrice = sheetView.findViewById(R.id.editPrice);
        TextView textAiCategory = sheetView.findViewById(R.id.textAiCategory);
        TextView textCategoryStatus = sheetView.findViewById(R.id.textCategoryStatus);
        TextView textPriceAdvice = sheetView.findViewById(R.id.textPriceAdvice);
        TextView textPriceReasoning = sheetView.findViewById(R.id.textPriceReasoning);

        TextView chipHome = sheetView.findViewById(R.id.chipHome);
        TextView chipFashion = sheetView.findViewById(R.id.chipFashion);
        TextView chipFood = sheetView.findViewById(R.id.chipFood);
        TextView chipElectronics = sheetView.findViewById(R.id.chipElectronics);

        final String[] currentCategory = {"Home & Decor"};
        final boolean[] isHumanOverridden = {false};
        final int[] categoryRequest = {0};

        Runnable updateCategoryAndPrice = () -> {
            String title = editTitle.getText() != null ? editTitle.getText().toString() : "";
            String desc = editDescription.getText() != null ? editDescription.getText().toString() : "";

            final int request = ++categoryRequest[0];
            if (!isHumanOverridden[0]) {
                MarketConnectAiService.ProductDraft draft = new MarketConnectAiService.ProductDraft(title, desc, "");
                MarketConnectAiService.getInstance().service().categoriseProductAsync(draft, new MarketConnectAiService.AiCallback<>() {
                    @Override
                    public void onSuccess(MarketConnectAiService.ProductCategorisation result) {
                        if (request != categoryRequest[0] || isHumanOverridden[0] || !dialog.isShowing()) return;
                        currentCategory[0] = result.category != null && result.category.isKnown() ? result.category.label() : "Home & Decor";
                        textAiCategory.setText("Suggested category: " + currentCategory[0] + " (" + (int)(result.confidenceScore * 100) + "% match)");
                        textCategoryStatus.setText("Based on your listing details. Change it if needed:");

                        updateCategoryChipsUI(currentCategory[0], chipHome, chipFashion, chipFood, chipElectronics);
                        fetchPriceAdvice(currentCategory[0], title, textPriceAdvice, textPriceReasoning, editPrice);
                    }

                    @Override
                    public void onError(MarketConnectAiService.AIError error) {
                        fetchPriceAdvice(currentCategory[0], title, textPriceAdvice, textPriceReasoning, editPrice);
                    }
                });
            } else {
                fetchPriceAdvice(currentCategory[0], title, textPriceAdvice, textPriceReasoning, editPrice);
            }
        };

        View.OnClickListener onChipClickListener = v -> {
            isHumanOverridden[0] = true;
            if (v.getId() == R.id.chipHome) currentCategory[0] = "Home & Decor";
            else if (v.getId() == R.id.chipFashion) currentCategory[0] = "Fashion";
            else if (v.getId() == R.id.chipFood) currentCategory[0] = "Food";
            else if (v.getId() == R.id.chipElectronics) currentCategory[0] = "Electronics";

            textAiCategory.setText("⚡ Category: " + currentCategory[0] + " (Human Override)");
            textCategoryStatus.setText("Manual override active. Price advisor recalculated below:");
            updateCategoryChipsUI(currentCategory[0], chipHome, chipFashion, chipFood, chipElectronics);

            String title = editTitle.getText() != null ? editTitle.getText().toString() : "";
            fetchPriceAdvice(currentCategory[0], title, textPriceAdvice, textPriceReasoning, editPrice);
        };

        chipHome.setOnClickListener(onChipClickListener);
        chipFashion.setOnClickListener(onChipClickListener);
        chipFood.setOnClickListener(onChipClickListener);
        chipElectronics.setOnClickListener(onChipClickListener);

        android.text.TextWatcher draftWatcher = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { updateCategoryAndPrice.run(); }
            public void afterTextChanged(android.text.Editable s) {}
        };
        editTitle.addTextChangedListener(draftWatcher);
        editDescription.addTextChangedListener(draftWatcher);

        sheetView.findViewById(R.id.buttonPublish).setOnClickListener(v -> {
            String title = editTitle.getText() != null ? editTitle.getText().toString().trim() : "";
            String desc = editDescription.getText() != null ? editDescription.getText().toString().trim() : "";
            String priceStr = editPrice.getText() != null ? editPrice.getText().toString().trim() : "";
            double price;
            try {
                price = Double.parseDouble(priceStr);
                if (!Double.isFinite(price) || price <= 0) throw new NumberFormatException();
            } catch (NumberFormatException invalid) {
                editPrice.setError("Enter a price greater than zero");
                return;
            }

            if (title.isEmpty()) {
                Toast.makeText(this, "Please enter a product title", Toast.LENGTH_SHORT).show();
                return;
            }

            String imgUrl = "https://images.unsplash.com/photo-1610701596007-11502861dcfa?w=1200";
            if ("Fashion".equals(currentCategory[0])) imgUrl = "https://images.unsplash.com/photo-1591561954557-26941169b49e?w=1200";
            else if ("Food".equals(currentCategory[0])) imgUrl = "https://images.unsplash.com/photo-1447933601403-0c6688de566e?w=1200";

            Product newProduct = new Product(
                    "p_" + System.currentTimeMillis(),
                    title,
                    desc,
                    currentCategory[0],
                    price,
                    "ZMW",
                    imgUrl,
                    UserSession.get().getStoreName(),
                    null,
                    1,
                    0,
                    true
            );

            MarketRepository.get().addProduct(newProduct, () -> {
                Toast.makeText(this, "Listing published successfully to Soweto Feed!", Toast.LENGTH_LONG).show();
                dialog.dismiss();
            });
        });

        dialog.show();
        updateCategoryAndPrice.run();
    }

    private void updateCategoryChipsUI(String selected, TextView chipHome, TextView chipFashion, TextView chipFood, TextView chipElectronics) {
        MarketConnectAiService.ProductCategory category = MarketConnectAiService.ProductCategory.parse(selected);
        setChipStyle(chipHome, category == MarketConnectAiService.ProductCategory.HOME_DECOR);
        setChipStyle(chipFashion, category == MarketConnectAiService.ProductCategory.CLOTHING);
        setChipStyle(chipFood, category.isFood());
        setChipStyle(chipElectronics, category == MarketConnectAiService.ProductCategory.ELECTRONICS);
    }

    private void setChipStyle(TextView chip, boolean selected) {
        chip.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
        chip.setTextColor(selected ? 0xFF183A2C : 0xFF334155);
    }

    private void fetchPriceAdvice(String categoryLabel, String title, TextView textPriceAdvice, TextView textPriceReasoning, EditText editPrice) {
        MarketConnectAiService.ProductCategory cat = MarketConnectAiService.ProductCategory.parse(categoryLabel);
        MarketConnectAiService.PriceAdviceRequest request = new MarketConnectAiService.PriceAdviceRequest(
                title, cat, MarketConnectAiService.Unit.PIECE, null, "Soweto Market"
        );
        MarketConnectAiService.getInstance().service().advisePriceAsync(request, new MarketConnectAiService.AiCallback<>() {
            @Override
            public void onSuccess(MarketConnectAiService.PriceAdvice advice) {
                textPriceAdvice.setText(String.format(Locale.getDefault(),
                        "Price guidance: ZMW %,.2f (Range: ZMW %,.2f - ZMW %,.2f)",
                        advice.suggestedPrice.doubleValue(),
                        advice.lowPrice.doubleValue(),
                        advice.highPrice.doubleValue()));
                textPriceReasoning.setText(advice.reasoning);
                if (editPrice.getText() == null || editPrice.getText().toString().isEmpty()) {
                    editPrice.setText(String.format(Locale.getDefault(), "%.2f", advice.suggestedPrice.doubleValue()));
                }
            }

            @Override
            public void onError(MarketConnectAiService.AIError error) {}
        });
    }

    private void showAskAiBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_sheet_ask_ai, null);
        dialog.setContentView(sheetView);

        EditText editPrompt = sheetView.findViewById(R.id.editPrompt);
        LinearLayout chatContainer = sheetView.findViewById(R.id.chatContainer);
        ScrollView chatScrollView = sheetView.findViewById(R.id.chatScrollView);

        TextView promptBowls = sheetView.findViewById(R.id.promptBowls);
        TextView promptCoffee = sheetView.findViewById(R.id.promptCoffee);
        TextView promptBags = sheetView.findViewById(R.id.promptBags);

        Runnable sendAction = () -> {
            String query = editPrompt.getText() != null ? editPrompt.getText().toString().trim() : "";
            if (query.isEmpty()) return;

            editPrompt.setText("");
            addUserChatMessage(chatContainer, query);
            chatScrollView.post(() -> chatScrollView.fullScroll(View.FOCUS_DOWN));

            LiveData<List<Product>> results = MarketRepository.get().searchNaturalLanguage(query);
            results.observe(this, new Observer<List<Product>>() {
                @Override public void onChanged(List<Product> matches) {
                    if (matches == null) return;
                    results.removeObserver(this);
                    if (!dialog.isShowing()) return;
                    String reply = matches.isEmpty() ? "No matching products found. Try another category or budget."
                        : "I found " + matches.get(0).title + " for " + matches.get(0).formattedPrice()
                            + (matches.size() > 1 ? " and " + (matches.size() - 1) + " other matching item(s)." : ".");
                    addAiChatMessage(chatContainer, reply);
                    chatScrollView.post(() -> chatScrollView.fullScroll(View.FOCUS_DOWN));
                }
            });
        };

        sheetView.findViewById(R.id.buttonSend).setOnClickListener(v -> sendAction.run());

        View.OnClickListener promptClickListener = v -> {
            if (v.getId() == R.id.promptBowls) editPrompt.setText("handcrafted wooden bowl under 300 ZMW");
            else if (v.getId() == R.id.promptCoffee) editPrompt.setText("roasted coffee beans from Mbala");
            else if (v.getId() == R.id.promptBags) editPrompt.setText("Chitenge tote bag in Fashion");
            sendAction.run();
        };

        promptBowls.setOnClickListener(promptClickListener);
        promptCoffee.setOnClickListener(promptClickListener);
        promptBags.setOnClickListener(promptClickListener);

        dialog.show();
    }

    private void addUserChatMessage(LinearLayout container, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(14f);
        tv.setPadding(28, 20, 28, 20);

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(0xFFC85A3D);
        gd.setCornerRadius(24f);
        tv.setBackground(gd);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.gravity = android.view.Gravity.END;
        lp.setMargins(60, 10, 0, 10);
        tv.setLayoutParams(lp);
        container.addView(tv);
    }

    private void addAiChatMessage(LinearLayout container, String text) {
        com.google.android.material.card.MaterialCardView card = new com.google.android.material.card.MaterialCardView(this);
        card.setCardBackgroundColor(0xFF183A2C);
        card.setRadius(24f);
        card.setCardElevation(0f);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(28, 20, 28, 20);

        TextView title = new TextView(this);
        title.setText("✨ AI Assistant");
        title.setTextColor(0xFFBAE6FD);
        title.setTextSize(12f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView body = new TextView(this);
        body.setText(text);
        body.setTextColor(0xFFF8FAFC);
        body.setTextSize(14f);
        body.setPadding(0, 8, 0, 0);

        inner.addView(title);
        inner.addView(body);
        card.addView(inner);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, 10, 60, 10);
        card.setLayoutParams(lp);
        container.addView(card);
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
