package com.example.sowetomarketplace.ui.listing;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.example.sowetomarketplace.data.model.Product;

/** Keeps the editable listing and original metadata together across recreation. */
public class ListingDraftViewModel extends ViewModel {
    public final MutableLiveData<String> title = new MutableLiveData<>("");
    public final MutableLiveData<String> description = new MutableLiveData<>("");
    public final MutableLiveData<String> category = new MutableLiveData<>("Home & Decor");
    public final MutableLiveData<String> price = new MutableLiveData<>("");
    public final MutableLiveData<String> stockText = new MutableLiveData<>("1");
    public final MutableLiveData<Integer> stock = new MutableLiveData<>(1);
    public final MutableLiveData<Boolean> pickup = new MutableLiveData<>(true);
    public final MutableLiveData<Boolean> delivery = new MutableLiveData<>(true);
    public final MutableLiveData<String> imageUri = new MutableLiveData<>("");
    public final MutableLiveData<String> listingId = new MutableLiveData<>("");
    public final MutableLiveData<String> priceUnit = new MutableLiveData<>("piece");
    public final MutableLiveData<String> location = new MutableLiveData<>("Soweto Market, Lusaka");
    public final MutableLiveData<String> openingHour = new MutableLiveData<>("8");
    public final MutableLiveData<String> closingHour = new MutableLiveData<>("17");
    public Product original;
    public boolean categoryOverridden;
    public boolean restoredEdits;
    public boolean saving;
}
