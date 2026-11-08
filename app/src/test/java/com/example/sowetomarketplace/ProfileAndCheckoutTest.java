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
import org.robolectric.RuntimeEnvironment;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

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
 @Test public void vendorShelfShowsOnlyPersistedOwnedListings() throws Exception {
  com.example.sowetomarketplace.data.local.AppDatabase.resetForTests();
  com.example.sowetomarketplace.data.repo.MarketRepository.resetForTests();
  com.example.sowetomarketplace.data.repo.MarketRepository.init(RuntimeEnvironment.getApplication());
  UserSession.get().loginAsSeller("Naledi", "seller@example.com", "Naledi Studio");
  Product owned = new Product("owned","Owned Bowl","Local","Home & Decor",100,"ZMW","","Naledi Studio","",0,0,false);
  owned.sellerAccountId = UserSession.get().getAccountId(); owned.listingStatus = "LIVE";
  CountDownLatch saved = new CountDownLatch(1);
  com.example.sowetomarketplace.data.local.AppDatabase.databaseWriteExecutor.execute(() -> {
   com.example.sowetomarketplace.data.local.AppDatabase.getDatabase(RuntimeEnvironment.getApplication()).productDao().insert(com.example.sowetomarketplace.data.local.ProductEntity.fromDomain(owned)); saved.countDown();
  });
  assertTrue(saved.await(5, TimeUnit.SECONDS));
  ProfileActivity activity=Robolectric.buildActivity(ProfileActivity.class).setup().get();
  android.os.Looper.getMainLooper().getQueue();
  shadowOf(android.os.Looper.getMainLooper()).idle();
  android.widget.LinearLayout rows=activity.findViewById(R.id.vendorListingContainer);
  assertTrue(rows.getChildCount() > 0);
  assertTrue(containsText(rows,"Owned Bowl"));
 }
 @Test public void cartMovesToExplicitDemoReview() {
  CartRepository.get().addToCart(new Product("one","Bowl","Local","Home & Decor",100,"ZMW","","Studio","",0,0,false));
  CartActivity cart=Robolectric.buildActivity(CartActivity.class).setup().get();
  cart.findViewById(R.id.btnCheckout).performClick();
  assertEquals(OrderReviewActivity.class.getName(), shadowOf(cart).getNextStartedActivity().getComponent().getClassName());
  OrderReviewActivity review=Robolectric.buildActivity(OrderReviewActivity.class).setup().get();
  assertTrue(((android.widget.TextView)review.findViewById(R.id.textDemoNotice)).getText().toString().contains("no real payment"));
 }
 private boolean containsText(android.view.View view,String text){
  if(view instanceof android.widget.TextView && ((android.widget.TextView)view).getText().toString().contains(text))return true;
  if(view instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)view;for(int i=0;i<group.getChildCount();i++)if(containsText(group.getChildAt(i),text))return true;}
  return false;
 }

}
