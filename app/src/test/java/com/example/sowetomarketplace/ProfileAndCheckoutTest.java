package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.example.sowetomarketplace.ui.cart.CartActivity;
import com.example.sowetomarketplace.ui.cart.OrderReviewActivity;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class ProfileAndCheckoutTest {
 @Before public void reset(){ UserSession.get().logout(); CartRepository.get().clearCart(); }
 @Test public void customerProfileHasNoSellerShelf() {
  UserSession.get().loginAsCustomer("Thandi", "buyer@example.com");
  ProfileActivity activity=Robolectric.buildActivity(ProfileActivity.class).setup().get();
  assertNotNull(activity.findViewById(R.id.customerProfileRoot)); assertNull(activity.findViewById(R.id.btnNewListing));
 }
 @Test public void vendorProfileOpensGuidedListing() {
  UserSession.get().loginAsSeller("Naledi", "seller@example.com", "Naledi Studio");
  ProfileActivity activity=Robolectric.buildActivity(ProfileActivity.class).setup().get();
  activity.findViewById(R.id.btnNewListing).performClick();
  assertEquals("com.example.sowetomarketplace.ui.listing.NewListingActivity", shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
 }
 @Test public void cartMovesToExplicitDemoReview() {
  CartRepository.get().addToCart(new Product("one","Bowl","Local","Home & Decor",100,"ZMW","","Studio","",0,0,false));
  CartActivity cart=Robolectric.buildActivity(CartActivity.class).setup().get();
  cart.findViewById(R.id.btnCheckout).performClick();
  assertEquals(OrderReviewActivity.class.getName(), shadowOf(cart).getNextStartedActivity().getComponent().getClassName());
  OrderReviewActivity review=Robolectric.buildActivity(OrderReviewActivity.class).setup().get();
  assertTrue(((android.widget.TextView)review.findViewById(R.id.textDemoNotice)).getText().toString().contains("no real payment"));
 }
}
