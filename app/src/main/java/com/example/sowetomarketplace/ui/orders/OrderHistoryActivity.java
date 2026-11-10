package com.example.sowetomarketplace.ui.orders;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.RoleSelectionActivity;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.local.OrderItemEntity;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.RemoteConfig;
import com.example.sowetomarketplace.data.repo.OrderRepository;
import com.example.sowetomarketplace.data.repo.ReviewRepository;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class OrderHistoryActivity extends AppCompatActivity {
    private static final String EXTRA_RECEIPT_ORDER_ID = "receipt_order_id";

    public static Intent receiptIntent(Context context, String orderId) {
        return new Intent(context, OrderHistoryActivity.class).putExtra(EXTRA_RECEIPT_ORDER_ID, orderId);
    }

    private LinearLayout rows;
    private OrderRepository repository;
    private String accountId;
    private boolean seller;
    private String receiptOrderId;
    private boolean ordersLoaded;
    private boolean itemsLoaded;
    private List<DemoOrderEntity> orders = new ArrayList<>();
    private List<OrderItemEntity> items = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!authorized()) { leave(); return; }
        accountId = UserSession.get().getAccountId(); seller = UserSession.get().isSeller();
        if (!seller) receiptOrderId = getIntent().getStringExtra(EXTRA_RECEIPT_ORDER_ID);
        ScrollView scroll = new ScrollView(this); scroll.setBackgroundColor(getColor(R.color.surface));
        rows = new LinearLayout(this); rows.setOrientation(LinearLayout.VERTICAL); rows.setPadding(dp(20),dp(24),dp(20),dp(24));
        scroll.addView(rows); setContentView(scroll);
        repository = OrderRepository.get(this);
        if (seller) repository.vendorItems(accountId).observe(this, values -> {
            items = values == null ? new ArrayList<>() : values; render();
        });
        else {
            repository.customerOrders(accountId).observe(this, values -> {
                orders = values == null ? new ArrayList<>() : values;
                ordersLoaded = true;
                render();
            });
            repository.customerItems(accountId).observe(this, values -> {
                items = values == null ? new ArrayList<>() : values;
                itemsLoaded = true;
                render();
            });
        }
        render();
    }
    @Override protected void onResume() {
        super.onResume();
        if (accountId != null && (!authorized() || !accountId.equals(UserSession.get().getAccountId()))) { leave(); return; }
        if (repository != null) repository.refresh();
    }
    private boolean authorized() {
        return UserSession.get().isAuthenticated() && (UserSession.get().isSeller() || UserSession.get().isCustomer());
    }
    private void leave() { startActivity(new Intent(this, RoleSelectionActivity.class)); finish(); }

    private void render() {
        rows.removeAllViews();
        String heading = seller ? "Customer orders" : receiptOrderId != null ? "Demo receipt & tracking" : "My orders";
        TextView title = text(heading); title.setTextSize(27); title.setTypeface(null,Typeface.BOLD); rows.addView(title);
        rows.addView(text("Placed → Accepted → Ready → Completed\nPayments in this prototype are simulated."));
        Button refresh = button("Refresh orders"); refresh.setOnClickListener(v -> repository.refresh()); rows.addView(refresh);
        if (seller) renderVendor();
        else if (receiptOrderId != null) renderReceipt();
        else renderCustomer();
        Button back=button("Back"); back.setOnClickListener(v -> finish()); rows.addView(back);
    }
    private void renderCustomer() {
        if (orders.isEmpty() && items.isEmpty()) { rows.addView(text("No orders yet. Browse local products to place your first order.")); return; }
        for (DemoOrderEntity order : orders) {
            LinearLayout card = card();
            card.addView(text("Order " + shortId(order.orderId) + " · " + label(order.status)
                    + "\n" + DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(order.createdAt))
                    + "\n" + order.itemCount + " items · " + label(order.fulfillmentMethod)
                    + "\nTotal ZMW " + String.format(Locale.ROOT,"%.2f",order.totalMinor/100d)));
            boolean found=false;
            for (OrderItemEntity item : items) if (order.orderId.equals(item.orderId)) { addCustomerItem(card,item); found=true; }
            if (!found) card.addView(text("Item details are unavailable for this saved order."));
            Button receipt = button("View receipt & tracking");
            receipt.setOnClickListener(v -> startActivity(receiptIntent(this, order.orderId)));
            card.addView(receipt);
            rows.addView(card);
        }
    }

    private void renderReceipt() {
        for (DemoOrderEntity order : orders) {
            if (!receiptOrderId.equals(order.orderId)) continue;
            LinearLayout receipt = card();
            TextView reference = text("Order reference\n" + order.orderId);
            reference.setTextIsSelectable(true);
            receipt.addView(reference);
            receipt.addView(text("Status: " + label(order.status) + "\n"
                    + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(order.createdAt))
                    + "\nFulfillment: " + label(order.fulfillmentMethod)
                    + "\nPayment: " + simulatedPayment(order.paymentMethod)));
            if ("DELIVERY".equals(order.fulfillmentMethod) && order.deliveryAddress != null
                    && !order.deliveryAddress.trim().isEmpty()) {
                receipt.addView(text("Delivery address: " + order.deliveryAddress));
            }
            boolean hasItems = false;
            for (OrderItemEntity item : items) {
                if (!order.orderId.equals(item.orderId)) continue;
                hasItems = true;
                receipt.addView(text(item.titleSnapshot + " × " + item.quantity
                        + " · " + money(item.unitPriceMinor * item.quantity)
                        + "\n" + money(item.unitPriceMinor) + " each · " + label(item.vendorStatus)));
                String next = OrderRepository.nextStatus(item.vendorStatus);
                if (item.vendorAccountId == null && !RemoteConfig.enabled() && next != null) {
                    Button simulate = button("Simulate " + label(next));
                    simulate.setOnClickListener(v -> {
                        simulate.setEnabled(false);
                        repository.advanceDemoItem(item.orderItemId, result -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (!result.isSuccess()) {
                                simulate.setEnabled(true);
                                Toast.makeText(this, result.message, Toast.LENGTH_LONG).show();
                            }
                        });
                    });
                    receipt.addView(simulate);
                }
            }
            if (!hasItems) receipt.addView(text(itemsLoaded ? "Item details are unavailable." : "Loading items…"));
            receipt.addView(text("Subtotal: " + money(order.subtotalMinor)
                    + "\nDelivery fee: " + money(order.deliveryFeeMinor)
                    + "\nTotal: " + money(order.totalMinor)
                    + "\nNo real payment was taken."));
            rows.addView(receipt);
            return;
        }
        rows.addView(text(ordersLoaded ? "Receipt unavailable. You can refresh orders to check again." : "Loading receipt…"));
    }

    private static String money(long minor) {
        return String.format(Locale.ROOT, "ZMW %.2f", minor / 100d);
    }

    private static String simulatedPayment(String method) {
        if ("MOBILE_MONEY_SIMULATED".equals(method)) return "Simulated Mobile Money";
        if ("CASH_SIMULATED".equals(method)) return "Simulated cash";
        return "Simulated payment";
    }

    private void addCustomerItem(LinearLayout card, OrderItemEntity item) {
        card.addView(text(item.titleSnapshot + " × " + item.quantity + "\n" + label(item.vendorStatus)));
        Button detail=button("View product"); detail.setOnClickListener(v -> openProduct(item.productId)); card.addView(detail);
        if (item.vendorAccountId != null && "COMPLETED".equals(item.vendorStatus)) {
            Button review=button("Leave a review"); review.setOnClickListener(v -> review(item)); card.addView(review);
        }
    }
    private void renderVendor() {
        if (items.isEmpty()) { rows.addView(text("No customer orders for your store yet.")); return; }
        for (OrderItemEntity item : items) {
            LinearLayout card=card();
            card.addView(text(item.titleSnapshot + " × " + item.quantity + "\nOrder " + shortId(item.orderId)
                    + " · " + label(item.vendorStatus) + "\nZMW " + String.format(Locale.ROOT,"%.2f",item.unitPriceMinor*item.quantity/100d)));
            TextView fulfillment=text("Loading fulfillment details…");card.addView(fulfillment);
            repository.vendorFulfillment(item.orderId, details -> {
                if(isFinishing())return;
                if(details==null){fulfillment.setText("Fulfillment details unavailable.");return;}
                String value="Fulfillment: " + label(details.method);
                if("DELIVERY".equals(details.method) && details.address!=null && !details.address.trim().isEmpty())value+="\nAddress: " + details.address;
                if(details.notes!=null && !details.notes.trim().isEmpty())value+="\nCustomer notes: " + details.notes;
                fulfillment.setText(value);
            });
            String next=OrderRepository.nextStatus(item.vendorStatus);
            if (next != null) {
                Button action=button("Mark " + next.toLowerCase(Locale.ROOT));
                action.setOnClickListener(v -> {
                    action.setEnabled(false);
                    repository.advanceItem(item.orderItemId,result -> {
                        if (isFinishing()) return;
                        action.setEnabled(true);
                        if (!result.isSuccess()) Toast.makeText(this,result.message,Toast.LENGTH_LONG).show();
                    });
                }); card.addView(action);
            }
            rows.addView(card);
        }
    }
    private void review(OrderItemEntity item) {
        LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(20),dp(8),dp(20),dp(8));
        form.addView(text("Review " + item.titleSnapshot + "\nChoose 1 to 5 stars and describe your purchase."));
        RatingBar rating=new RatingBar(this); rating.setNumStars(5); rating.setStepSize(1); rating.setRating(5);
        form.addView(rating,new LinearLayout.LayoutParams(-2,-2));
        EditText comment=new EditText(this); comment.setHint("Your review"); comment.setMinLines(3); comment.setMaxLines(6);
        comment.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        comment.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)}); form.addView(comment);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Leave a review").setView(form)
                .setPositiveButton("Submit review",null).setNegativeButton("Cancel",null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String message=comment.getText().toString().trim();
            if(message.isEmpty()){comment.setError("Enter a review");return;}
            if(rating.getRating()<1){Toast.makeText(this,"Choose a rating",Toast.LENGTH_SHORT).show();return;}
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            ReviewRepository.get(this).submit(item.orderItemId,Math.round(rating.getRating()),message,result -> runOnUiThread(() -> {
                if(isFinishing())return;
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                if(result.isSuccess()){dialog.dismiss();Toast.makeText(this,"Review saved",Toast.LENGTH_LONG).show();}
                else {comment.setError(result.message);}
            }));
        })); dialog.show();
    }
    private void openProduct(String productId) {
        Intent detail=new Intent(); detail.setClassName(this,"com.example.sowetomarketplace.ui.product.ProductDetailActivity");
        detail.putExtra("product_id",productId); startActivity(detail);
    }
    private LinearLayout card() {
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(8),dp(8),dp(8),dp(8));card.setBackgroundResource(R.drawable.bg_shelf_card);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.topMargin=dp(14);card.setLayoutParams(params);return card;
    }
    private TextView text(String value){TextView view=new TextView(this);view.setText(value);view.setTextColor(getColor(R.color.blue_900));view.setTextSize(16);view.setPadding(dp(8),dp(10),dp(8),dp(10));return view;}
    private Button button(String label){Button view=new Button(this);view.setText(label);return view;}
    private String shortId(String id){return id==null?"":id.substring(0,Math.min(8,id.length()));}
    private String label(String value){return value==null?"":value.replace('_',' ').toLowerCase(Locale.ROOT);}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}
