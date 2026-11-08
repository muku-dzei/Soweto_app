package com.example.sowetomarketplace;
import static org.junit.Assert.*;
import android.widget.RadioButton;
import android.widget.TextView;
import com.example.sowetomarketplace.data.model.*;
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.example.sowetomarketplace.ui.cart.OrderReviewActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class PickupReviewTotalTest {
 @Test public void pickupSelectionImmediatelyRemovesDeliveryChargeFromReview(){
  UserSession.get().logout();CartRepository.resetForTests();
  CartRepository.get().addToCart(new Product("pickup-test","Bowl","","HOME",40,"ZMW","","Shop","",0,0,false));
  OrderReviewActivity activity=Robolectric.buildActivity(OrderReviewActivity.class).setup().get();
  ((RadioButton)activity.findViewById(R.id.radioPickup)).performClick();
  assertTrue(((TextView)activity.findViewById(R.id.textReviewTotal)).getText().toString().contains("40.00"));
  assertTrue(((TextView)activity.findViewById(R.id.textOrderItems)).getText().toString().contains("Free"));
  activity.finish();CartRepository.resetForTests();
 }
}
