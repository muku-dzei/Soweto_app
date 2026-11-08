package com.example.sowetomarketplace;
import static org.junit.Assert.*;
import androidx.recyclerview.widget.RecyclerView;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class StockCardRefreshTest {
 @Test public void existingCardPublishesStockAndUnitChanges()throws Exception{
  UserSession.get().logout();MainActivity activity=Robolectric.buildActivity(MainActivity.class).setup().get();
  RecyclerView.Adapter<?> adapter=((RecyclerView)activity.findViewById(R.id.productList)).getAdapter();
  Method update=adapter.getClass().getDeclaredMethod("updateList",java.util.List.class);update.setAccessible(true);
  Product old=new Product("stock-card","Tomatoes","Fresh","Food",20,"ZMW","","Shop","",0,0,false);old.stockQuantity=10;
  update.invoke(adapter,Collections.singletonList(old));AtomicInteger changes=new AtomicInteger();
  adapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver(){@Override public void onItemRangeChanged(int position,int count){changes.addAndGet(count);}});
  Product next=new Product("stock-card","Tomatoes","Fresh","Food",20,"ZMW","","Shop","",0,0,false);next.stockQuantity=9;next.priceUnit="kg";
  update.invoke(adapter,Collections.singletonList(next));assertEquals("An existing card must rebind its live availability",1,changes.get());activity.finish();
 }
}
