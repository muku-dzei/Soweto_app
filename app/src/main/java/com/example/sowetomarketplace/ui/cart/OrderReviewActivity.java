package com.example.sowetomarketplace.ui.cart;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.example.sowetomarketplace.data.repo.CheckoutRepository;
import com.example.sowetomarketplace.data.repo.RepositoryResult;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.google.android.material.button.MaterialButton;
import java.util.Locale;

public class OrderReviewActivity extends AppCompatActivity {
 @Override protected void onCreate(Bundle state) {
  super.onCreate(state); setContentView(R.layout.activity_order_review);
  CartRepository cart = CartRepository.get();
  ((TextView)findViewById(R.id.textOrderItems)).setText(cart.getTotalItemCount() + " items from local sellers\nDelivery: ZMW 25.00");
  ((TextView)findViewById(R.id.textReviewTotal)).setText(String.format(Locale.getDefault(), "Total  ZMW %,.2f", cart.getTotalAmount()));
  findViewById(R.id.btnPlaceDemoOrder).setOnClickListener(v -> placeOrder());
 }
 private void placeOrder() {
  CartRepository cart = CartRepository.get(); if (cart.getTotalItemCount() == 0) { finish(); return; }
  if (!UserSession.get().isAuthenticated() || !UserSession.get().isCustomer()) { showError("Sign in as a customer to place an order"); return; }
  String notes = ((EditText)findViewById(R.id.editSellerNotes)).getText().toString();
  String address = ((EditText)findViewById(R.id.editDeliveryAddress)).getText().toString().trim();
  boolean pickup = ((android.widget.RadioGroup)findViewById(R.id.groupFulfilment)).getCheckedRadioButtonId() == R.id.radioPickup;
  String fulfilment = pickup ? "PICKUP" : "DELIVERY";
  if (!pickup && address.isEmpty()) { showError("Enter a delivery address"); return; }
  String payment = ((android.widget.RadioGroup)findViewById(R.id.groupReviewPayment)).getCheckedRadioButtonId() == R.id.radioReviewCash ? "CASH_SIMULATED" : "MOBILE_MONEY_SIMULATED";
  MaterialButton button = findViewById(R.id.btnPlaceDemoOrder); button.setEnabled(false); button.setText("Placing order…");
  CheckoutRepository.Request request = new CheckoutRepository.Request(UserSession.get().getAccountId(), fulfilment, address, notes, payment);
  new CheckoutRepository(AppDatabase.getDatabase(this)).placeOrder(request, result -> runOnUiThread(() -> {
   button.setEnabled(true); button.setText("Place demo order");
   if (!result.isSuccess()) { showError(result.message); return; }
   cart.clearMemoryAfterCheckout();
   new AlertDialog.Builder(this).setIcon(R.drawable.ic_soweto_emblem).setTitle("Demo order placed")
    .setMessage("Reference: " + result.value.orderId + "\nNo real payment was taken.").setCancelable(false)
    .setPositiveButton("Done", (dialog, which) -> finish()).show();
  }));
 }
 private void showError(String message) { new AlertDialog.Builder(this).setTitle("Order not placed").setMessage(message).setPositiveButton("OK", null).show(); }
}
