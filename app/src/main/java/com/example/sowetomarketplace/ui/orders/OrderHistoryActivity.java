package com.example.sowetomarketplace.ui.orders;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.local.OrderItemEntity;
import com.example.sowetomarketplace.data.model.UserSession;
import java.util.List;
import java.util.Locale;

public class OrderHistoryActivity extends AppCompatActivity {
    private LinearLayout rows;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this); rows = new LinearLayout(this); rows.setOrientation(LinearLayout.VERTICAL); rows.setPadding(24, 36, 24, 36); scroll.addView(rows); setContentView(scroll);
        title(UserSession.get().isSeller() ? "Customer orders" : "My orders");
        AppDatabase db = AppDatabase.getDatabase(this); String id = UserSession.get().getAccountId();
        if (UserSession.get().isSeller()) db.orderDao().vendorItems(id).observe(this, values -> renderVendor(db, id, values));
        else db.orderDao().orders(id).observe(this, this::renderCustomer);
    }
    private void title(String value) { TextView title = text(value); title.setTextSize(27); title.setTypeface(null, Typeface.BOLD); rows.addView(title); }
    private void renderCustomer(List<DemoOrderEntity> orders) {
        trim(); if (orders == null || orders.isEmpty()) { rows.addView(text("No orders yet.")); return; }
        for (DemoOrderEntity order : orders) rows.addView(text("Order " + shortId(order.orderId) + "\n" + order.itemCount + " items · " + order.fulfillmentMethod + "\nZMW " + String.format(Locale.ROOT, "%.2f", order.totalMinor / 100d) + " · " + order.status));
    }
    private void renderVendor(AppDatabase db, String vendorId, List<OrderItemEntity> items) {
        trim(); if (items == null || items.isEmpty()) { rows.addView(text("No customer orders for your store yet.")); return; }
        for (OrderItemEntity item : items) {
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(18,18,18,18);
            card.addView(text(item.titleSnapshot + " × " + item.quantity + "\nOrder " + shortId(item.orderId) + " · " + item.vendorStatus));
            if (!"COMPLETED".equals(item.vendorStatus)) { Button next = new Button(this); next.setText("Mark " + next(item.vendorStatus).toLowerCase(Locale.ROOT)); next.setOnClickListener(v -> AppDatabase.databaseWriteExecutor.execute(() -> db.orderDao().updateVendorStatus(vendorId, item.orderItemId, next(item.vendorStatus)))); card.addView(next); }
            rows.addView(card);
        }
    }
    private void trim() { while (rows.getChildCount() > 1) rows.removeViewAt(1); }
    private TextView text(String value) { TextView view = new TextView(this); view.setText(value); view.setTextColor(getColor(R.color.blue_900)); view.setTextSize(17); view.setPadding(12,16,12,16); return view; }
    private String shortId(String id) { return id == null ? "" : id.substring(0, Math.min(8, id.length())); }
    static String next(String status) { if ("PLACED".equals(status)) return "ACCEPTED"; if ("ACCEPTED".equals(status)) return "READY"; return "COMPLETED"; }
}
