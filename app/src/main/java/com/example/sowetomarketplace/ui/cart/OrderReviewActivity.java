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
import com.example.sowetomarketplace.data.repo.DemoOrderRepository;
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
  String id = "DEMO-" + System.currentTimeMillis();
  String notes = ((EditText)findViewById(R.id.editSellerNotes)).getText().toString();
  String fulfilment = ((android.widget.RadioGroup)findViewById(R.id.groupFulfilment)).getCheckedRadioButtonId() == R.id.radioPickup ? "Pickup from Soweto Market" : "Local delivery";
  String payment = ((android.widget.RadioGroup)findViewById(R.id.groupReviewPayment)).getCheckedRadioButtonId() == R.id.radioReviewCash ? "Cash (simulated)" : "Mobile Money (simulated)";
  DemoOrderRepository.get(this).placeDemoOrder(new DemoOrderEntity(id, UserSession.get().getEmail(),
    fulfilment, notes + (notes.isEmpty() ? "" : " · ") + payment, cart.getTotalAmount(), cart.getTotalItemCount(), System.currentTimeMillis()));
  new AlertDialog.Builder(this).setIcon(R.drawable.ic_soweto_emblem).setTitle("Demo order placed")
   .setMessage("Reference: " + id + "\nNo real payment was taken.").setCancelable(false)
   .setPositiveButton("Done", (dialog, which) -> { cart.clearCart(); finish(); }).show();
 }
}
