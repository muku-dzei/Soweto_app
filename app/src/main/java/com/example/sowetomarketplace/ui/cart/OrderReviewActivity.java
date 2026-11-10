package com.example.sowetomarketplace.ui.cart;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.RemoteConfig;
import com.example.sowetomarketplace.data.repo.*;
import com.example.sowetomarketplace.ui.orders.OrderHistoryActivity;
import com.google.android.material.button.MaterialButton;
import java.util.Locale;

public class OrderReviewActivity extends AppCompatActivity {
    private CheckoutViewModel model;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);setContentView(R.layout.activity_order_review);
        ((TextView)findViewById(R.id.textDemoNotice)).setText(RemoteConfig.enabled()
                ? "Payment is simulated; no real payment is taken. Placing this order saves it to the shared market for tracking and vendor fulfillment."
                : "Local demo: no real payment is taken. Placing this order saves it on this device for tracking and vendor fulfillment.");
        model=new ViewModelProvider(this).get(CheckoutViewModel.class);
        if(state!=null&&state.containsKey("checkoutRequestId"))model.requestId=state.getString("checkoutRequestId");
        ((RadioGroup) findViewById(R.id.groupFulfilment)).setOnCheckedChangeListener((group, id) -> {
            renderTotals();
            renderPayment();
        });
        ((RadioGroup) findViewById(R.id.groupReviewPayment)).setOnCheckedChangeListener((group, id) -> renderPayment());
        CartRepository.get().getCartItems().observe(this,items->renderTotals());renderTotals();
        renderPayment();
        findViewById(R.id.btnPlaceDemoOrder).setOnClickListener(v->placeOrder());
        model.busy().observe(this,busy->{MaterialButton button=findViewById(R.id.btnPlaceDemoOrder);button.setEnabled(!Boolean.TRUE.equals(busy));button.setText(Boolean.TRUE.equals(busy)?"Placing order…":"Place demo order");});
        model.result().observe(this,result->{
            if(result==null)return;model.consume();
            if(!result.isSuccess()){showError(result.message);return;}
            CartRepository.get().clearMemoryAfterCheckout();
            new AlertDialog.Builder(this).setIcon(R.drawable.ic_soweto_emblem).setTitle("Demo order placed")
                .setMessage("Reference: "+result.value.orderId+"\nNo real payment was taken.")
                .setCancelable(false)
                .setPositiveButton("View receipt & tracking", (d, w) -> {
                    startActivity(OrderHistoryActivity.receiptIntent(this, result.value.orderId));
                    finish();
                })
                .setNegativeButton("Done", (d, w) -> finish()).show();
        });
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putString("checkoutRequestId",model.requestId);super.onSaveInstanceState(out);}
    private boolean pickup(){return ((RadioGroup)findViewById(R.id.groupFulfilment)).getCheckedRadioButtonId()==R.id.radioPickup;}
    private void renderTotals(){
        CartRepository cart=CartRepository.get();long fee=pickup()?0:cart.getTotalItemCount()==0?0:2500;
        ((TextView)findViewById(R.id.textOrderItems)).setText(cart.getTotalItemCount()+" items from local sellers\n"+(pickup()?"Pickup: Free":"Delivery: ZMW 25.00"));
        ((TextView)findViewById(R.id.textReviewTotal)).setText(String.format(Locale.getDefault(),"Total  ZMW %,.2f",(cart.getSubtotalMinor()+fee)/100d));
        findViewById(R.id.editDeliveryAddress).setEnabled(!pickup());
    }
    private boolean payingCash() {
        return ((RadioGroup) findViewById(R.id.groupReviewPayment)).getCheckedRadioButtonId() == R.id.radioReviewCash;
    }

    private void renderPayment() {
        boolean cash = payingCash();
        findViewById(R.id.mobileMoneyFields).setVisibility(cash ? View.GONE : View.VISIBLE);
        RadioButton cashOption = findViewById(R.id.radioReviewCash);
        cashOption.setText(pickup() ? "Cash on pickup (simulated)" : "Cash on delivery (simulated)");
        if (cash) ((EditText) findViewById(R.id.editMobileMoneyNumber)).setError(null);
    }

    private void placeOrder(){
        UserSession session=UserSession.get();if(!session.isAuthenticated()||!session.isCustomer()){showError("Sign in as a customer to place an order");return;}
        if(CartRepository.get().getTotalItemCount()==0){showError("Your cart is empty");return;}
        String address=((EditText)findViewById(R.id.editDeliveryAddress)).getText().toString().trim();
        if(!pickup()&&address.isEmpty()){showError("Enter a delivery address");return;}
        String notes=((EditText)findViewById(R.id.editSellerNotes)).getText().toString();
        boolean cash = payingCash();
        if (!cash) {
            EditText wallet = findViewById(R.id.editMobileMoneyNumber);
            String number = wallet.getText().toString().trim().replace(" ", "").replace("-", "");
            if (!number.matches("[+]?[0-9]{9,15}")) {
                wallet.setError("Enter a demo phone number with 9 to 15 digits");
                wallet.requestFocus();
                return;
            }
            wallet.setError(null);
        }
        String payment = cash ? "CASH_SIMULATED" : "MOBILE_MONEY_SIMULATED";
        model.submit(AppDatabase.getDatabase(this),new CheckoutRepository.Request(session.getAccountId(),pickup()?"PICKUP":"DELIVERY",address,notes,payment));
    }
    private void showError(String message){new AlertDialog.Builder(this).setTitle("Order not placed").setMessage(message).setPositiveButton("OK",null).show();}
}
