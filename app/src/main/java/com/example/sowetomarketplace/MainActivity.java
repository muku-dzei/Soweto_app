package com.example.sowetomarketplace;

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

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        RecyclerView recyclerView = findViewById(R.id.productList);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductAdapter(Coil.imageLoader(getApplicationContext()));
        recyclerView.setAdapter(adapter);

        findViewById(R.id.category_all).setOnClickListener(v -> setCategory("All"));
        findViewById(R.id.category_home).setOnClickListener(v -> setCategory("Home"));
        findViewById(R.id.category_fashion).setOnClickListener(v -> setCategory("Fashion"));
        findViewById(R.id.category_food).setOnClickListener(v -> setCategory("Food"));

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.tab_feed) {
                selectedCategory = "All";
                updateCategoryChips();
                showProducts(MarketRepository.get().feed());
                return true;
            }
            if (id == R.id.tab_discover) {
                showProducts(MarketRepository.get().discover());
                return true;
            }
            if (id == R.id.tab_sell) {
                showSellBottomSheet();
                return true;
            }
            if (id == R.id.tab_ask) {
                showAskAiBottomSheet();
                return true;
            }
            if (id == R.id.tab_profile) {
                Toast.makeText(this, "Profile is under construction", Toast.LENGTH_SHORT).show();
                return true;
            }
            return false;
        });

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
        setCategoryChip(R.id.category_all, "All".equals(selectedCategory));
        setCategoryChip(R.id.category_home, "Home".equals(selectedCategory));
        setCategoryChip(R.id.category_fashion, "Fashion".equals(selectedCategory));
        setCategoryChip(R.id.category_food, "Food".equals(selectedCategory));
    }

    private void setCategoryChip(int viewId, boolean selected) {
        View chip = findViewById(viewId);
        chip.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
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

        Runnable updateCategoryAndPrice = () -> {
            String title = editTitle.getText() != null ? editTitle.getText().toString() : "";
            String desc = editDescription.getText() != null ? editDescription.getText().toString() : "";

            if (!isHumanOverridden[0]) {
                MarketConnectAiService.ProductDraft draft = new MarketConnectAiService.ProductDraft(title, desc, "");
                MarketConnectAiService.getInstance().service().categoriseProductAsync(draft, new MarketConnectAiService.AiCallback<>() {
                    @Override
                    public void onSuccess(MarketConnectAiService.ProductCategorisation result) {
                        currentCategory[0] = result.category != null && result.category.isKnown() ? result.category.label() : "Home & Decor";
                        textAiCategory.setText("✨ AI Category Prediction: " + currentCategory[0] + " (" + (int)(result.confidenceScore * 100) + "% confidence)");
                        textCategoryStatus.setText("Auto-selected by AI. Tap a chip below if incorrect:");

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

        sheetView.findViewById(R.id.buttonPublish).setOnClickListener(v -> {
            String title = editTitle.getText() != null ? editTitle.getText().toString().trim() : "";
            String desc = editDescription.getText() != null ? editDescription.getText().toString().trim() : "";
            String priceStr = editPrice.getText() != null ? editPrice.getText().toString().trim() : "100.00";
            double price = 100.00;
            try { price = Double.parseDouble(priceStr); } catch (Exception ignored) {}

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
                    "Soweto Seller",
                    null,
                    1,
                    0,
                    true
            );

            MarketRepository.get().addProduct(newProduct);
            Toast.makeText(this, "Listing published successfully to Soweto Feed!", Toast.LENGTH_LONG).show();
            dialog.dismiss();
        });

        dialog.show();
        updateCategoryAndPrice.run();
    }

    private void updateCategoryChipsUI(String selected, TextView chipHome, TextView chipFashion, TextView chipFood, TextView chipElectronics) {
        setChipStyle(chipHome, "Home & Decor".equals(selected));
        setChipStyle(chipFashion, "Fashion".equals(selected));
        setChipStyle(chipFood, "Food".equals(selected));
        setChipStyle(chipElectronics, "Electronics".equals(selected));
    }

    private void setChipStyle(TextView chip, boolean selected) {
        chip.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
        chip.setTextColor(selected ? 0xFF0F172A : 0xFF334155);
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
                        "💡 AI Price Advisor: Suggested ZMW %,.2f (Range: ZMW %,.2f - ZMW %,.2f)",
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

            MarketConnectAiService.getInstance().service().parseSearchAsync(query, new MarketConnectAiService.AiCallback<>() {
                @Override
                public void onSuccess(MarketConnectAiService.SearchQuery parsed) {
                    List<Product> matches = new ArrayList<>();
                    List<Product> discoverList = MarketRepository.get().discover().getValue();
                    if (discoverList != null) {
                        for (Product p : discoverList) {
                            if (parsed.maxPrice != null && p.price > parsed.maxPrice.doubleValue()) continue;
                            if (parsed.category != MarketConnectAiService.ProductCategory.UNKNOWN) {
                                if (p.category == null || !p.category.toLowerCase(Locale.ROOT).contains(parsed.category.label().toLowerCase(Locale.ROOT))) continue;
                            }
                            matches.add(p);
                        }
                    }

                    StringBuilder reply = new StringBuilder();
                    if (!matches.isEmpty()) {
                        Product top = matches.get(0);
                        reply.append("I found ").append(top.title).append(" (").append(top.category).append(") for ").append(top.formattedPrice()).append(" in Soweto Market!");
                        if (matches.size() > 1) {
                            reply.append(" Plus ").append(matches.size() - 1).append(" other matching item(s).");
                        }
                    } else {
                        reply.append("I searched Soweto Market for '").append(parsed.keywordText().isEmpty() ? query : parsed.keywordText()).append("'. ");
                        if (parsed.maxPrice != null) {
                            reply.append("Budget max: ZMW ").append(String.format(Locale.getDefault(), "%.2f", parsed.maxPrice.doubleValue())).append(". ");
                        }
                        reply.append("Check out the Trending feed for similar handcrafted items!");
                    }

                    addAiChatMessage(chatContainer, reply.toString());
                    chatScrollView.post(() -> chatScrollView.fullScroll(View.FOCUS_DOWN));
                }

                @Override
                public void onError(MarketConnectAiService.AIError error) {
                    addAiChatMessage(chatContainer, "I can help you find products under specific prices in Kwacha (ZMW) or by category!");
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
        gd.setColor(0xFF2563C9);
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
        card.setCardBackgroundColor(0xFF0F172A);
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
                            && oldProduct.aiTagged == newProduct.aiTagged;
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
            String category = product.category == null ? "" : product.category;
            holder.titleText.setText(product.title);
            holder.descriptionText.setText(product.description);
            holder.categoryText.setText(category);
            holder.priceText.setText(product.formattedPrice());
            holder.sellerText.setText(product.sellerName);
            holder.likesText.setText(String.valueOf(product.likes));
            holder.commentsText.setText(String.valueOf(product.comments));
            holder.aiBadge.setVisibility(product.aiTagged ? View.VISIBLE : View.GONE);
            holder.availabilityText.setText("Local seller");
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
                    : 0xFFDCFCE7;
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
                likesText.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_heart, 0, 0, 0);
                commentsText.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_comment, 0, 0, 0);
            }
        }
    }
}
