package com.example.sowetomarketplace.ui.guide;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.LiveData;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import com.example.sowetomarketplace.data.insights.MarketInsightsEngine;
import com.example.sowetomarketplace.data.insights.MarketInsightsRepository;
import com.example.sowetomarketplace.data.insights.MarketGuideRules;
import com.example.sowetomarketplace.ui.product.ProductDetailActivity;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class MarketGuideActivity extends AppCompatActivity {
    private EditText input, budget;
    private Spinner category;
    private TextView message;
    private LinearLayout results;
    private MarketInsightsRepository repository;
    private LiveData<MarketInsightsEngine.Comparison> comparison;
    private final MarketConnectAiService.LocalSearchParser parser = new MarketConnectAiService.LocalSearchParser();
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_market_guide);
        input = findViewById(R.id.guideQuery); category = findViewById(R.id.guideCategory);
        budget = findViewById(R.id.guideBudget);
        message = findViewById(R.id.guideMessage); results = findViewById(R.id.guideResults);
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
        findViewById(R.id.guideCompare).setOnClickListener(v -> search());
        findViewById(R.id.guideHelp).setOnClickListener(v -> showHelp());
        input.setOnEditorActionListener((v, action, event) -> { if (action == EditorInfo.IME_ACTION_SEARCH) { search(); return true; } return false; });
        message.setText("Enter a product to see actual active offers. Prices and stock come from the current marketplace data.");
        String query = getIntent().getStringExtra("query");
        if (query != null && !query.isBlank()) { input.setText(query); search(); }
    }
    private void search() {
        if (comparison != null) comparison.removeObservers(this);
        results.removeAllViews();
        budget.setError(null);
        String answer = MarketGuideRules.helpAnswer(input.getText().toString());
        if (answer != null) { message.setText(answer); return; }
        MarketConnectAiService.AIResult<MarketConnectAiService.SearchQuery> parsed = parser.parse(input.getText().toString());
        if (!(parsed instanceof MarketConnectAiService.AIResult.Success<MarketConnectAiService.SearchQuery> success)) {
            message.setText("Enter a product name, for example rice or wooden bowl."); return;
        }
        MarketConnectAiService.SearchQuery query = success.data();
        if (query.needsClarification()) {
            StringBuilder prompts = new StringBuilder();
            for (MarketConnectAiService.Clarification clarification : query.clarifications) prompts.append(clarification.question).append("\n");
            message.setText(prompts.toString().trim()); return;
        }
        int selected = category.getSelectedItemPosition();
        String override = selected == 0 ? null : selected == 1 ? "" : (String) category.getSelectedItem();
        message.setText("Finding active offers…");
        try {
            MarketInsightsEngine.Request request = MarketGuideRules.withTotalBudget(MarketInsightsRepository.request(query, override), budget.getText().toString());
            comparison = repository.comparison(request);
            comparison.observe(this, this::render);
        } catch (ArithmeticException invalidAmount) { message.setText("That amount is too large. Please enter a smaller quantity or budget."); }
        catch (IllegalArgumentException invalidBudget) { budget.setError(invalidBudget.getMessage()); message.setText(invalidBudget.getMessage()); }
    }
    private void showHelp() {
        String[] topics = {"How do I order?", "How do I pay?", "How do I collect my order?", "Privacy", "Administrator help", "Contact support", "English language help"};
        new AlertDialog.Builder(this).setTitle("Market help (English)").setItems(topics, (dialog, position) -> {
            String topic = position == topics.length - 1 ? "help" : topics[position];
            new AlertDialog.Builder(this).setTitle(topics[position]).setMessage(MarketGuideRules.helpAnswer(topic)).setPositiveButton("Close", null).show();
        }).setNegativeButton("Close", null).show();
    }
    private void render(MarketInsightsEngine.Comparison comparison) {
        results.removeAllViews(); message.setText(comparison.message);
        for (MarketInsightsEngine.PriceGroup group : comparison.groups) {
            TextView heading = text(group.title + " · " + group.unit); heading.setTypeface(null, Typeface.BOLD); results.addView(heading);
            if (group.hasComparableHistory()) results.addView(text(group.freshSampleCount + " offers updated within 7 days. Listed range: "
                    + money(group.currency, group.minUnitPriceMinor) + "–" + money(group.currency, group.maxUnitPriceMinor) + " per " + group.unit + "."));
            else results.addView(text("Insufficient recent comparable offers for a price range (" + group.freshSampleCount + " updated within 7 days)."));
            for (MarketInsightsEngine.Offer offer : group.offers) {
                MarketInsightsEngine.Listing listing = offer.listing;
                LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(12),dp(8),dp(12),dp(16));
                card.addView(text(listing.sellerName + "\n" + money(listing.currency, listing.unitPriceMinor) + " per " + listing.unit
                        + "\n" + offer.quantity.stripTrailingZeros().toPlainString() + " " + listing.unit + " · Total " + money(listing.currency, offer.totalMinor)
                        + "\nStock: " + listing.stock + " " + listing.unit + "\n" + updated(offer)));
                Button open = new Button(this); open.setText("View " + listing.title);
                open.setOnClickListener(v -> startActivity(new Intent(this, ProductDetailActivity.class).putExtra("product_id", listing.id)));
                card.addView(open); results.addView(card);
            }
        }
    }
    private String updated(MarketInsightsEngine.Offer offer) {
        if (offer.freshness == MarketInsightsEngine.Freshness.UNKNOWN) return "Update date unknown — confirm price with seller.";
        String date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(offer.listing.updatedAt));
        return (offer.freshness == MarketInsightsEngine.Freshness.STALE ? "Stale listing (over 7 days): " : "Updated: ") + date;
    }
    private String money(String currency, long minor) { return currency + " " + String.format(Locale.ROOT, "%.2f", minor / 100d); }
    private TextView text(String content) { TextView view = new TextView(this); view.setText(content); view.setTextSize(16); view.setTextColor(getColor(R.color.blue_900)); view.setPadding(0, dp(10), 0, dp(6)); return view; }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
