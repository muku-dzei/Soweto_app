package com.example.sowetomarketplace;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import coil.Coil;
import coil.ImageLoader;
import coil.request.ImageRequest;

import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.example.sowetomarketplace.ui.AddProductDialog;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class MainActivity extends AppCompatActivity {

    private final List<Product> allProducts = new ArrayList<>();
    private final Observer<List<Product>> productObserver = products -> {
        allProducts.clear();
        if (products != null) {
            allProducts.addAll(products);
        }
        applyCategoryFilter();
    };
    private ProductAdapter adapter;
    private LiveData<List<Product>> activeSource;
    private String selectedCategory = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        MarketRepository.init(getApplicationContext());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        RecyclerView recyclerView = findViewById(R.id.productList);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductAdapter(Coil.imageLoader(getApplicationContext()));
        recyclerView.setAdapter(adapter);

        findViewById(R.id.category_all).setOnClickListener(v -> setCategory("All"));
        findViewById(R.id.category_home).setOnClickListener(v -> setCategory("Home"));
        findViewById(R.id.category_fashion).setOnClickListener(v -> setCategory("Fashion"));
        findViewById(R.id.category_food).setOnClickListener(v -> setCategory("Food"));

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.tab_feed) {
                selectedCategory = "All";
                updateCategoryChips();
                showProducts(MarketRepository.get().feed());
                return true;
            }
            if (id == R.id.tab_discover) {
                showProducts(MarketRepository.get().discover());
                return true;
            }
            if (id == R.id.tab_sell) {
                new AddProductDialog().show(getSupportFragmentManager(), "AddProductDialog");
                return true;
            }
            if (id == R.id.tab_ask) {
                Toast.makeText(this, "AI shopping assistant is coming soon", Toast.LENGTH_SHORT).show();
                return true;
            }
            if (id == R.id.tab_profile) {
                startActivity(new android.content.Intent(this, ProfileActivity.class));
                return true;
            }
            return false;
        });

        showProducts(MarketRepository.get().feed());
    }

    private void showProducts(LiveData<List<Product>> source) {
        if (activeSource != null) {
            activeSource.removeObserver(productObserver);
        }
        activeSource = source;
        activeSource.observe(this, productObserver);
    }

    private void setCategory(String category) {
        selectedCategory = category;
        updateCategoryChips();
        applyCategoryFilter();
    }

    private void updateCategoryChips() {
        setCategoryChip(R.id.category_all, "All".equals(selectedCategory));
        setCategoryChip(R.id.category_home, "Home".equals(selectedCategory));
        setCategoryChip(R.id.category_fashion, "Fashion".equals(selectedCategory));
        setCategoryChip(R.id.category_food, "Food".equals(selectedCategory));
    }

    private void setCategoryChip(int viewId, boolean selected) {
        View chip = findViewById(viewId);
        chip.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
    }

    private void applyCategoryFilter() {
        List<Product> filtered = new ArrayList<>();
        for (Product product : allProducts) {
            if ("All".equals(selectedCategory)
                    || (product.category != null
                    && product.category.toLowerCase(Locale.ROOT)
                    .contains(selectedCategory.toLowerCase(Locale.ROOT)))) {
                filtered.add(product);
            }
        }
        adapter.updateList(filtered);
    }

    private static class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ViewHolder> {

        private final List<Product> items = new ArrayList<>();
        private final ImageLoader imageLoader;

        ProductAdapter(ImageLoader imageLoader) {
            this.imageLoader = imageLoader;
        }

        public void updateList(List<Product> products) {
            List<Product> updated = products == null
                    ? new ArrayList<>()
                    : new ArrayList<>(products);
            DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return items.size();
                }

                @Override
                public int getNewListSize() {
                    return updated.size();
                }

                @Override
                public boolean areItemsTheSame(int oldPosition, int newPosition) {
                    return Objects.equals(items.get(oldPosition).id, updated.get(newPosition).id);
                }

                @Override
                public boolean areContentsTheSame(int oldPosition, int newPosition) {
                    Product oldProduct = items.get(oldPosition);
                    Product newProduct = updated.get(newPosition);
                    return Objects.equals(oldProduct.title, newProduct.title)
                            && Objects.equals(oldProduct.description, newProduct.description)
                            && Objects.equals(oldProduct.category, newProduct.category)
                            && Double.compare(oldProduct.price, newProduct.price) == 0
                            && Objects.equals(oldProduct.currency, newProduct.currency)
                            && Objects.equals(oldProduct.imageUrl, newProduct.imageUrl)
                            && Objects.equals(oldProduct.sellerName, newProduct.sellerName)
                            && oldProduct.likes == newProduct.likes
                            && oldProduct.comments == newProduct.comments
                            && oldProduct.aiTagged == newProduct.aiTagged;
                }
            });
            items.clear();
            items.addAll(updated);
            diff.dispatchUpdatesTo(this);
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_product_card, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Product product = items.get(position);
            String category = product.category == null ? "" : product.category;
            holder.titleText.setText(product.title);
            holder.descriptionText.setText(product.description);
            holder.categoryText.setText(category);
            holder.priceText.setText(product.formattedPrice());
            holder.sellerText.setText(product.sellerName);
            holder.likesText.setText(String.valueOf(product.likes));
            holder.commentsText.setText(String.valueOf(product.comments));
            holder.aiBadge.setVisibility(product.aiTagged ? View.VISIBLE : View.GONE);
            holder.availabilityText.setText("Local seller");
            holder.productImage.setBackground(createBackground(category));

            ImageRequest request = new ImageRequest.Builder(holder.productImage.getContext())
                    .data(product.imageUrl)
                    .target(holder.productImage)
                    .placeholder(createBackground(category))
                    .error(createBackground(category))
                    .crossfade(true)
                    .build();
            imageLoader.enqueue(request);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private GradientDrawable createBackground(String category) {
            int color = category != null && category.contains("Food") ? 0xFFFDE68A
                    : category != null && category.contains("Fashion") ? 0xFFDDEAFE
                    : category != null && category.contains("Decor") ? 0xFFF5D0FE
                    : 0xFFDCFCE7;
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(0f);
            gd.setColor(color);
            return gd;
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final ImageView productImage;
            final TextView categoryText;
            final TextView titleText;
            final TextView descriptionText;
            final TextView priceText;
            final TextView sellerText;
            final TextView likesText;
            final TextView commentsText;
            final TextView aiBadge;
            final TextView availabilityText;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                productImage = itemView.findViewById(R.id.productImage);
                categoryText = itemView.findViewById(R.id.categoryText);
                titleText = itemView.findViewById(R.id.titleText);
                descriptionText = itemView.findViewById(R.id.descriptionText);
                priceText = itemView.findViewById(R.id.priceText);
                sellerText = itemView.findViewById(R.id.sellerText);
                likesText = itemView.findViewById(R.id.likesText);
                commentsText = itemView.findViewById(R.id.commentsText);
                aiBadge = itemView.findViewById(R.id.aiBadge);
                availabilityText = itemView.findViewById(R.id.availabilityText);
                likesText.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_heart, 0, 0, 0);
                commentsText.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_comment, 0, 0, 0);
            }
        }
    }
}
