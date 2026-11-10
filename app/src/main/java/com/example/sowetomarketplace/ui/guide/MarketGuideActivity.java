package com.example.sowetomarketplace.ui.guide;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.LiveData;
import coil.Coil;
import coil.request.ImageRequest;
import com.example.sowetomarketplace.MainActivity;
import com.example.sowetomarketplace.ProfileActivity;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import com.example.sowetomarketplace.data.insights.MarketInsightsEngine;
import com.example.sowetomarketplace.data.insights.MarketInsightsRepository;
import com.example.sowetomarketplace.data.insights.MarketGuideRules;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.RemoteSync;
import com.example.sowetomarketplace.data.repo.VendorProfileRepository;
import com.example.sowetomarketplace.ui.product.ProductDetailActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MarketGuideActivity extends AppCompatActivity {
    private EditText input, budget;
    private Spinner category;
    private TextView message, resultNote;
    private ChipGroup activeFilters;
    private View optionalFilters;
    private MaterialButton filterToggle;
    private boolean searched;
    private LinearLayout results;
    private MarketInsightsRepository repository;
    private LiveData<MarketInsightsEngine.Comparison> comparison;
    private final MarketConnectAiService.LocalSearchParser parser = new MarketConnectAiService.LocalSearchParser();
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_market_guide);
        input = findViewById(R.id.guideQuery); category = findViewById(R.id.guideCategory);
        budget = findViewById(R.id.guideBudget);
        message = findViewById(R.id.guideMessage); results = findViewById(R.id.guideResults);
        resultNote = findViewById(R.id.guideResultNote);
        activeFilters = findViewById(R.id.guideActiveFilters);
        optionalFilters = findViewById(R.id.guideOptionalFilters);
        filterToggle = findViewById(R.id.guideFilterToggle);
        repository = new MarketInsightsRepository(this);
        List<String> categories = new ArrayList<>(); categories.add("Automatic category"); categories.add("All categories");
        for (MarketConnectAiService.ProductCategory value : MarketConnectAiService.ProductCategory.values()) if (value.isKnown()) categories.add(value.label());
        category.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories));
        repository.categories().observe(this, values -> {
            String selected = category.getSelectedItem() == null ? "Automatic category" : category.getSelectedItem().toString();
            List<String> available = new ArrayList<>(); available.add("Automatic category"); available.add("All categories"); available.addAll(values);
            category.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, available));
            int position = available.indexOf(selected); category.setSelection(position < 0 ? 0 : position);
        });
        findViewById(R.id.guideBack).setOnClickListener(v -> finish());
        setupNavigation();
        findViewById(R.id.guideCompare).setOnClickListener(v -> search());
        findViewById(R.id.guideHelp).setOnClickListener(v -> showHelp());
        filterToggle.setOnClickListener(v -> showOptionalFilters(optionalFilters.getVisibility() != View.VISIBLE));
        findViewById(R.id.guideQuickBudget).setOnClickListener(v -> quickSearch("ZMW 350"));
        findViewById(R.id.guideQuickPickup).setOnClickListener(v -> quickSearch("Under ZMW 350, pickup only"));
        findViewById(R.id.guideQuickBags).setOnClickListener(v -> quickSearch("Two bags under ZMW 400"));
        input.setOnEditorActionListener((v, action, event) -> { if (action == EditorInfo.IME_ACTION_SEARCH) { search(); return true; } return false; });
        message.setText("What are you shopping for?");
        showResultNote("Enter a product, a seller name, or a budget in ZMW. Only in-stock offers are shown.");
        String query = getIntent().getStringExtra("query");
        if (state == null && query != null && !query.isBlank()) {
            input.setText(query);
            search();
        }
    }

    private void setupNavigation() {
        BottomNavigationView navigation = findViewById(R.id.guideBottomNav);
        navigation.getMenu().findItem(R.id.tab_sell).setVisible(false);
        if (UserSession.get().isSeller()) navigation.getMenu().findItem(R.id.tab_profile).setTitle("My Store");
        navigation.setSelectedItemId(R.id.tab_ask);
        navigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.tab_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
            } else if (id == R.id.tab_feed || id == R.id.tab_trends) {
                startActivity(new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra(MainActivity.EXTRA_SHOW_TRENDS, id == R.id.tab_trends));
                finish();
            }
            return id == R.id.tab_ask;
        });
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("guideSearched", searched);
        state.putBoolean("guideFiltersOpen", optionalFilters.getVisibility() == View.VISIBLE);
        super.onSaveInstanceState(state);
    }

    @Override protected void onRestoreInstanceState(Bundle state) {
        super.onRestoreInstanceState(state);
        showOptionalFilters(state.getBoolean("guideFiltersOpen"));
        if (state.getBoolean("guideSearched")) search();
    }

    private void showOptionalFilters(boolean show) {
        optionalFilters.setVisibility(show ? View.VISIBLE : View.GONE);
        filterToggle.setText(show ? "Hide filters" : "Show filters");
    }

    private void quickSearch(String query) {
        category.setSelection(0);
        budget.setText("");
        input.setText(query);
        showOptionalFilters(false);
        search();
    }

    private void showResultNote(String note) {
        resultNote.setText(note);
        resultNote.setVisibility(note.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void search() {
        searched = true;
        InputMethodManager keyboard = getSystemService(InputMethodManager.class);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(input.getWindowToken(), 0);
        if (comparison != null) comparison.removeObservers(this);
        results.removeAllViews();
        activeFilters.removeAllViews();
        activeFilters.setVisibility(View.GONE);
        showResultNote("");
        budget.setError(null);
        String raw = input.getText().toString().trim();
        String budgetText = budget.getText().toString().trim();
        String answer = raw.matches("(?s).*\\d.*") || !budgetText.isEmpty() ? null : MarketGuideRules.helpAnswer(raw);
        if (answer != null) { message.setText(answer); return; }
        int selected = category.getSelectedItemPosition();
        String override = selected <= 0 ? null : selected == 1 ? "" : (String) category.getSelectedItem();
        String productQuery = MarketGuideRules.productQuery(raw);
        try {
            MarketInsightsEngine.Request base;
            if (productQuery.isBlank() && !budgetText.isEmpty()) {
                base = new MarketInsightsEngine.Request(java.util.Collections.emptyList(), override,
                        null, null, null, false, "ZMW");
            } else {
                MarketConnectAiService.AIResult<MarketConnectAiService.SearchQuery> parsed = parser.parse(productQuery);
                if (!(parsed instanceof MarketConnectAiService.AIResult.Success<MarketConnectAiService.SearchQuery> success)) {
                    message.setText("Enter a product or budget, for example rice or ZMW 350.");
                    return;
                }
                MarketConnectAiService.SearchQuery query = success.data();
                if (query.needsClarification()) {
                    StringBuilder prompts = new StringBuilder();
                    for (MarketConnectAiService.Clarification clarification : query.clarifications) {
                        prompts.append(clarification.question).append("\n");
                    }
                    message.setText(prompts.toString().trim());
                    return;
                }
                if (query.keywords.isEmpty() && query.maxPrice == null && budgetText.isEmpty()) {
                    message.setText("Enter a product name or a maximum budget.");
                    return;
                }
                base = MarketInsightsRepository.request(query, override);
            }
            MarketInsightsEngine.Request request = MarketGuideRules.withTotalBudget(
                    MarketGuideRules.withFulfilment(base, raw), budgetText);
            showActiveFilters(request);
            message.setText("Finding active offers…");
            comparison = repository.comparison(request);
            comparison.observe(this, value -> render(value, request));
            RemoteSync.refresh();
        } catch (ArithmeticException invalidAmount) {
            message.setText("That amount is too large. Please enter a smaller quantity or budget.");
        } catch (IllegalArgumentException invalidBudget) {
            showOptionalFilters(true);
            budget.setError(invalidBudget.getMessage());
            message.setText(invalidBudget.getMessage());
        }
    }
    private void showHelp() {
        String[] topics = {"How do I order?", "How do I pay?", "How do I collect my order?", "Privacy", "Administrator help", "Contact support", "English language help"};
        new AlertDialog.Builder(this).setTitle("Market help (English)").setItems(topics, (dialog, position) -> {
            String topic = position == topics.length - 1 ? "help" : topics[position];
            new AlertDialog.Builder(this).setTitle(topics[position]).setMessage(MarketGuideRules.helpAnswer(topic)).setPositiveButton("Close", null).show();
        }).setNegativeButton("Close", null).show();
    }
    private void render(MarketInsightsEngine.Comparison comparison, MarketInsightsEngine.Request request) {
        results.removeAllViews();
        Map<String, List<TextView>> sellerLabels = new LinkedHashMap<>();
        boolean hasBudget = request.budgetMinor != null || request.maximumTotalMinor != null;
        if (hasBudget) {
            int count = comparison.offers.size();
            message.setText((count == 0 ? "No listings within budget" : count + (count == 1
                    ? " listing within budget" : " listings within budget")));
            showResultNote("Listed prices exclude delivery fees.");
            for (MarketInsightsEngine.Offer offer : comparison.offers) {
                addOffer(offer, request, sellerLabels);
            }
            if (count == 0 && comparison.closestOverBudget != null) {
                TextView heading = text("Closest option above budget");
                heading.setTypeface(null, Typeface.BOLD);
                results.addView(heading);
                addOffer(comparison.closestOverBudget, request, sellerLabels);
            }
        } else {
            message.setText(comparison.message);
            for (MarketInsightsEngine.PriceGroup group : comparison.groups) {
                TextView heading = text(group.title + " · " + group.unit);
                heading.setTypeface(null, Typeface.BOLD);
                results.addView(heading);
                if (group.hasComparableHistory()) results.addView(text(group.freshSampleCount
                        + " recent offers · " + money(group.currency, group.minUnitPriceMinor) + "–"
                        + money(group.currency, group.maxUnitPriceMinor) + " per " + group.unit));
                for (MarketInsightsEngine.Offer offer : group.offers) addOffer(offer, request, sellerLabels);
            }
        }
        if (!sellerLabels.isEmpty()) {
            VendorProfileRepository profiles = VendorProfileRepository.get(this);
            sellerLabels.forEach((id, labels) -> profiles.load(id, profile -> {
                if (isDestroyed() || profile == null || !profile.verified) return;
                for (TextView label : labels) label.append(" · Verified seller");
            }));
        }
    }

    private void showActiveFilters(MarketInsightsEngine.Request request) {
        if (request.budgetMinor != null) {
            String scope = request.perUnitBudget ? " per unit"
                    : request.quantity.compareTo(java.math.BigDecimal.ONE) == 0 ? " per item" : " total";
            addFilter(money(request.currency, request.budgetMinor) + scope + " max");
        }
        if (request.maximumTotalMinor != null) {
            addFilter(money(request.currency, request.maximumTotalMinor) + " total max");
        }
        if (request.fulfilment == MarketInsightsEngine.Fulfilment.PICKUP) addFilter("Pickup only");
        if (request.fulfilment == MarketInsightsEngine.Fulfilment.DELIVERY) addFilter("Delivery only");
        addFilter("In stock");
        activeFilters.setVisibility(View.VISIBLE);
    }

    private void addFilter(String label) {
        Chip chip = new Chip(this);
        chip.setText(label);
        chip.setChipBackgroundColor(ColorStateList.valueOf(getColor(R.color.sand_100)));
        chip.setTextColor(getColor(R.color.blue_900));
        chip.setCheckable(false);
        chip.setClickable(false);
        activeFilters.addView(chip);
    }

    private void addOffer(MarketInsightsEngine.Offer offer, MarketInsightsEngine.Request request,
                          Map<String, List<TextView>> sellerLabels) {
        MarketInsightsEngine.Listing listing = offer.listing;
        View card = getLayoutInflater().inflate(R.layout.item_market_guide_offer, results, false);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) card.getLayoutParams();
        params.topMargin = dp(10);
        results.addView(card, params);

        ImageView image = card.findViewById(R.id.guideOfferPhoto);
        if (!listing.imageUrl.isBlank()) {
            Coil.imageLoader(this).enqueue(new ImageRequest.Builder(this).data(listing.imageUrl).target(image).build());
        } else {
            image.setVisibility(View.GONE);
        }
        ((TextView) card.findViewById(R.id.guideOfferTitle)).setText(listing.title);
        TextView seller = card.findViewById(R.id.guideOfferSeller);
        seller.setText(listing.sellerName.isBlank() ? "Seller name unavailable" : listing.sellerName);
        if (listing.vendorId.isBlank()) seller.append(" · Demo listing");
        else sellerLabels.computeIfAbsent(listing.vendorId, ignored -> new ArrayList<>()).add(seller);

        ((TextView) card.findViewById(R.id.guideOfferPrice)).setText(money(listing.currency, offer.totalMinor));
        String quantity = offer.quantity.stripTrailingZeros().toPlainString() + " " + listing.unit;
        ((TextView) card.findViewById(R.id.guideOfferStock)).setText(quantity + " selected · "
                + listing.stock + " in stock\n" + updated(offer));

        List<String> budgetLines = new ArrayList<>();
        if (request.budgetMinor != null) {
            long amount = request.perUnitBudget ? listing.unitPriceMinor : offer.totalMinor;
            budgetLines.add(budgetDifference(listing.currency, request.budgetMinor - amount)
                    + (request.perUnitBudget ? " per " + listing.unit : ""));
        }
        if (request.maximumTotalMinor != null) {
            budgetLines.add(budgetDifference(listing.currency, request.maximumTotalMinor - offer.totalMinor));
        }
        if (!budgetLines.isEmpty()) {
            TextView badge = card.findViewById(R.id.guideOfferBudget);
            badge.setText(String.join("\n", budgetLines));
            badge.setVisibility(View.VISIBLE);
        }

        View open = card.findViewById(R.id.guideOfferOpen);
        open.setContentDescription("View " + listing.title);
        open.setOnClickListener(v -> startActivity(new Intent(this, ProductDetailActivity.class)
                .putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, listing.id)));
    }

    private String budgetDifference(String currency, long minor) {
        if (minor == 0) return "Exactly on budget";
        return money(currency, Math.abs(minor)) + (minor > 0 ? " left" : " over budget");
    }
    private String updated(MarketInsightsEngine.Offer offer) {
        if (offer.freshness == MarketInsightsEngine.Freshness.UNKNOWN) return "Update date unavailable";
        String date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(offer.listing.updatedAt));
        return (offer.freshness == MarketInsightsEngine.Freshness.STALE ? "Last updated: " : "Updated: ") + date;
    }
    private String money(String currency, long minor) { return currency + " " + String.format(Locale.ROOT, "%.2f", minor / 100d); }
    private TextView text(String content) { TextView view = new TextView(this); view.setText(content); view.setTextSize(16); view.setTextColor(getColor(R.color.blue_900)); view.setPadding(0, dp(10), 0, dp(6)); return view; }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
