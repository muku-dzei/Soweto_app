package com.example.sowetomarketplace.ui.cart;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import coil.Coil;
import coil.ImageLoader;
import coil.request.ImageRequest;

import com.example.sowetomarketplace.R;
import com.example.sowetomarketplace.data.model.CartItem;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;

public class CartActivity extends AppCompatActivity {

    private TextView tvCartItemCountHeader;
    private View layoutEmptyCart;
    private View layoutCartContent;
    private RecyclerView rvCartItems;
    private TextView tvSubtotalValue;
    private TextView tvDeliveryFeeValue;
    private TextView tvTotalValue;
    private RadioGroup rgPaymentMethods;
    private View layoutMobileMoneyFields;
    private View layoutCardFields;
    private TextInputEditText etMoMoNumber;
    private TextInputEditText etCardNumber;
    private MaterialButton btnCheckout;

    private CartAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_cart);

        View root = findViewById(R.id.cart_root);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        initViews();
        setupRecyclerView();
        setupPaymentSelection();
        setupClickListeners();
        observeCartData();
    }

    private void initViews() {
        tvCartItemCountHeader = findViewById(R.id.tvCartItemCountHeader);
        layoutEmptyCart = findViewById(R.id.layoutEmptyCart);
        layoutCartContent = findViewById(R.id.layoutCartContent);
        rvCartItems = findViewById(R.id.rvCartItems);
        tvSubtotalValue = findViewById(R.id.tvSubtotalValue);
        tvDeliveryFeeValue = findViewById(R.id.tvDeliveryFeeValue);
        tvTotalValue = findViewById(R.id.tvTotalValue);
        rgPaymentMethods = findViewById(R.id.rgPaymentMethods);
        layoutMobileMoneyFields = findViewById(R.id.layoutMobileMoneyFields);
        layoutCardFields = findViewById(R.id.layoutCardFields);
        etMoMoNumber = findViewById(R.id.etMoMoNumber);
        etCardNumber = findViewById(R.id.etCardNumber);
        btnCheckout = findViewById(R.id.btnCheckout);
    }

    private void setupRecyclerView() {
        rvCartItems.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CartAdapter(Coil.imageLoader(getApplicationContext()));
        rvCartItems.setAdapter(adapter);
    }

    private void setupPaymentSelection() {
        rgPaymentMethods.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbMobileMoney) {
                layoutMobileMoneyFields.setVisibility(View.VISIBLE);
                layoutCardFields.setVisibility(View.GONE);
            } else if (checkedId == R.id.rbCard) {
                layoutMobileMoneyFields.setVisibility(View.GONE);
                layoutCardFields.setVisibility(View.VISIBLE);
            } else {
                layoutMobileMoneyFields.setVisibility(View.GONE);
                layoutCardFields.setVisibility(View.GONE);
            }
        });
    }

    private void setupClickListeners() {
        View btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        View btnBrowse = findViewById(R.id.btnBrowseProducts);
        if (btnBrowse != null) {
            btnBrowse.setOnClickListener(v -> finish());
        }

        btnCheckout.setOnClickListener(v -> attemptCheckout());
    }

    private void observeCartData() {
        CartRepository.get().getCartItems().observe(this, items -> {
            if (items == null || items.isEmpty()) {
                layoutEmptyCart.setVisibility(View.VISIBLE);
                layoutCartContent.setVisibility(View.GONE);
                tvCartItemCountHeader.setText("0 Items Selected");
            } else {
                layoutEmptyCart.setVisibility(View.GONE);
                layoutCartContent.setVisibility(View.VISIBLE);

                int itemCount = CartRepository.get().getTotalItemCount();
                tvCartItemCountHeader.setText(itemCount + (itemCount == 1 ? " Item Selected" : " Items Selected"));

                adapter.updateList(items);

                double subtotal = CartRepository.get().getSubtotal();
                double deliveryFee = CartRepository.get().getDeliveryFee();
                double total = CartRepository.get().getTotalAmount();

                tvSubtotalValue.setText(String.format(Locale.getDefault(), "ZMW %,.2f", subtotal));
                tvDeliveryFeeValue.setText(String.format(Locale.getDefault(), "ZMW %,.2f", deliveryFee));
                tvTotalValue.setText(String.format(Locale.getDefault(), "ZMW %,.2f", total));
                btnCheckout.setText(String.format(Locale.getDefault(), "Pay ZMW %,.2f & Complete Order", total));
            }
        });
    }

    private void attemptCheckout() {
        CartRepository cartRepo = CartRepository.get();
        if (cartRepo.getTotalItemCount() == 0) {
            Toast.makeText(this, "Your cart is empty!", Toast.LENGTH_SHORT).show();
            return;
        }

        int selectedPaymentId = rgPaymentMethods.getCheckedRadioButtonId();
        String paymentMethodName = "Mobile Money";

        if (selectedPaymentId == R.id.rbMobileMoney) {
            paymentMethodName = "📱 Mobile Money";
            String phone = etMoMoNumber.getText() != null ? etMoMoNumber.getText().toString().trim() : "";
            if (TextUtils.isEmpty(phone) || phone.length() < 9) {
                Toast.makeText(this, "Please enter a valid Mobile Money phone number", Toast.LENGTH_SHORT).show();
                return;
            }
        } else if (selectedPaymentId == R.id.rbCard) {
            paymentMethodName = "💳 Credit/Debit Card";
            String card = etCardNumber.getText() != null ? etCardNumber.getText().toString().trim() : "";
            if (TextUtils.isEmpty(card) || card.length() < 12) {
                Toast.makeText(this, "Please enter a valid 16-digit Card Number", Toast.LENGTH_SHORT).show();
                return;
            }
        } else if (selectedPaymentId == R.id.rbCash) {
            paymentMethodName = "💵 Cash on Delivery";
        }

        showReceiptDialog(paymentMethodName, cartRepo.getTotalAmount());
    }

    private void showReceiptDialog(String paymentMethod, double totalAmount) {
        String orderId = "SOWETO-" + (100000 + new Random().nextInt(899999));
        String userName = UserSession.get().getUserName();

        String message = "Order Reference: " + orderId + "\n"
                + "Customer: " + userName + "\n"
                + "Payment Method: " + paymentMethod + "\n"
                + "Total Paid: " + String.format(Locale.getDefault(), "ZMW %,.2f", totalAmount) + "\n\n"
                + "Thank you for supporting local Soweto makers! Your order is confirmed for delivery.";

        new AlertDialog.Builder(this)
                .setTitle("🎉 Order Successful!")
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton("Done", (dialog, which) -> {
                    CartRepository.get().clearCart();
                    finish();
                })
                .show();
    }

    private static class CartAdapter extends RecyclerView.Adapter<CartAdapter.ViewHolder> {

        private final List<CartItem> items = new ArrayList<>();
        private final ImageLoader imageLoader;

        CartAdapter(ImageLoader imageLoader) {
            this.imageLoader = imageLoader;
        }

        public void updateList(List<CartItem> newItems) {
            List<CartItem> updated = newItems == null ? new ArrayList<>() : new ArrayList<>(newItems);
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
                    return Objects.equals(items.get(oldPosition).product.id, updated.get(newPosition).product.id);
                }

                @Override
                public boolean areContentsTheSame(int oldPosition, int newPosition) {
                    CartItem oldItem = items.get(oldPosition);
                    CartItem newItem = updated.get(newPosition);
                    return oldItem.quantity == newItem.quantity
                            && Objects.equals(oldItem.product.title, newItem.product.title)
                            && Double.compare(oldItem.product.price, newItem.product.price) == 0;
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
                    .inflate(R.layout.item_cart_product, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            CartItem cartItem = items.get(position);
            holder.tvCartTitle.setText(cartItem.product.title);
            holder.tvCartSeller.setText(cartItem.product.sellerName);
            holder.tvCartUnitPrice.setText(String.format(Locale.getDefault(), "ZMW %,.2f each", cartItem.product.price));
            holder.tvCartItemTotal.setText(cartItem.getFormattedTotalPrice());
            holder.tvCartQuantity.setText(String.valueOf(cartItem.quantity));

            holder.btnIncrease.setOnClickListener(v -> CartRepository.get().updateQuantity(cartItem, 1));
            holder.btnDecrease.setOnClickListener(v -> CartRepository.get().updateQuantity(cartItem, -1));

            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(0f);
            gd.setColor(0xFFDBEAFE);
            holder.imgCartProduct.setBackground(gd);

            ImageRequest request = new ImageRequest.Builder(holder.imgCartProduct.getContext())
                    .data(cartItem.product.imageUrl)
                    .target(holder.imgCartProduct)
                    .placeholder(gd)
                    .error(gd)
                    .crossfade(true)
                    .build();
            imageLoader.enqueue(request);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final ImageView imgCartProduct;
            final TextView tvCartTitle;
            final TextView tvCartSeller;
            final TextView tvCartUnitPrice;
            final TextView tvCartItemTotal;
            final TextView tvCartQuantity;
            final View btnIncrease;
            final View btnDecrease;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                imgCartProduct = itemView.findViewById(R.id.imgCartProduct);
                tvCartTitle = itemView.findViewById(R.id.tvCartTitle);
                tvCartSeller = itemView.findViewById(R.id.tvCartSeller);
                tvCartUnitPrice = itemView.findViewById(R.id.tvCartUnitPrice);
                tvCartItemTotal = itemView.findViewById(R.id.tvCartItemTotal);
                tvCartQuantity = itemView.findViewById(R.id.tvCartQuantity);
                btnIncrease = itemView.findViewById(R.id.btnIncrease);
                btnDecrease = itemView.findViewById(R.id.btnDecrease);
            }
        }
    }
}
