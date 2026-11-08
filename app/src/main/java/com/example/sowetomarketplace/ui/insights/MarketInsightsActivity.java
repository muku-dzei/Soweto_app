package com.example.sowetomarketplace.ui.insights;

import android.os.Bundle;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.LiveData;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.insights.MarketInsightsEngine;
import com.example.sowetomarketplace.data.insights.MarketInsightsRepository;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.RemoteConfig;
import com.example.sowetomarketplace.data.remote.RemoteSync;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public final class MarketInsightsActivity extends AppCompatActivity {
    private TextView summary, syncStatus;
    private LinearLayout products;
    private LiveData<MarketInsightsEngine.Summary> observation;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_market_insights);
        summary = findViewById(R.id.insightsSummary); products = findViewById(R.id.insightsProducts);
        syncStatus = findViewById(R.id.insightsSyncStatus);
        findViewById(R.id.insightsBack).setOnClickListener(v -> finish());
        RemoteSync.status().observe(this, status -> {
            if (RemoteConfig.enabled() && UserSession.get().isAuthenticated() && UserSession.get().isSeller() && status != null && !status.isBlank()) syncStatus.setText(status);
        });
    }
    @Override protected void onResume() {
        super.onResume();
        if (observation != null) observation.removeObservers(this);
        UserSession session = UserSession.get();
        if (!session.isAuthenticated() || !session.isSeller()) {
            summary.setText("Sign in as a trader to view your store's completed sales."); products.removeAllViews(); syncStatus.setText(""); return;
        }
        String vendorId = session.getAccountId();
        products.removeAllViews(); summary.setText("Loading completed sales…");
        observation = new MarketInsightsRepository(this).vendorSummary(vendorId);
        observation.observe(this, data -> {
            UserSession current = UserSession.get();
            if (current.isAuthenticated() && current.isSeller() && vendorId.equals(current.getAccountId())) render(data);
            else { summary.setText("Sign in as a trader to view your store's completed sales."); products.removeAllViews(); syncStatus.setText(""); }
        });
        syncStatus.setText(RemoteConfig.enabled() ? "Refreshing shared sales…" : "Local demo history");
        RemoteSync.refresh();
    }
    private void render(MarketInsightsEngine.Summary data) {
        String period = DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(data.fromTime)) + "–" + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(data.toTime));
        String text = period + "\n" + data.completedItemCount + " completed order items · " + data.units + " listing units\nCompleted sales revenue: " + money(data.revenueMinor)
                + "\nSales recorded on " + data.distinctSalesDays + " distinct UTC order dates.";
        if (data.hasProjection) text += "\nObserved over " + data.observedDays + " days, including days without sales. Average: " + decimal(data.averageDailyUnits)
                + " listing units/day.\nRule-based next 7 days estimate: " + decimal(data.projectedNextSevenDays) + " listing units.";
        else text += "\nInsufficient history for a demand projection. Complete sales on at least 3 distinct days within the last 7 days.";
        summary.setText(text); products.removeAllViews();
        if (!data.topProducts.isEmpty()) { TextView heading = text("Top products by completed sales revenue"); heading.setTypeface(null, Typeface.BOLD); products.addView(heading); }
        for (MarketInsightsEngine.ProductTrend product : data.topProducts) {
            String row = product.title + "\n" + money(product.revenueMinor) + " · " + product.units + " listing units\n" + product.completedItemCount
                    + " completed items on " + product.distinctSalesDays + " distinct days.";
            if (product.hasProjection) {
                row += "\n" + product.observedDays + " observed days · " + decimal(product.averageDailyUnits) + " units/day. Next 7 days estimate: " + decimal(product.projectedNextSevenDays) + " units.";
                row += product.stockCoverDays == null ? "\nStock cover unavailable for this inactive or removed listing." : "\nCurrent stock cover estimate: " + decimal(product.stockCoverDays) + " days at that sales rate.";
            } else row += "\nInsufficient product history for a projection or stock cover estimate.";
            products.addView(text(row));
        }
    }
    private String money(long minor) { return "ZMW " + String.format(Locale.ROOT, "%.2f", minor / 100d); }
    private String decimal(double value) { return String.format(Locale.ROOT, "%.1f", value); }
    private TextView text(String value) { TextView view = new TextView(this); view.setText(value); view.setTextSize(17); view.setTextColor(getColor(R.color.blue_900)); int padding = Math.round(12 * getResources().getDisplayMetrics().density); view.setPadding(0,padding,0,padding); return view; }
}
